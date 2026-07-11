package com.campus.runner.modules.ocr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.ocr.dto.AdminOcrManualReviewDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrPageQueryDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrReprocessDTO;
import com.campus.runner.modules.ocr.dto.OcrManualReviewFieldDTO;
import com.campus.runner.modules.ocr.entity.OcrField;
import com.campus.runner.modules.ocr.entity.OcrJob;
import com.campus.runner.modules.ocr.entity.OcrReviewLog;
import com.campus.runner.modules.ocr.enums.OcrBusinessTypeEnum;
import com.campus.runner.modules.ocr.enums.OcrFieldStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrJobStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrReviewDecisionEnum;
import com.campus.runner.modules.ocr.enums.OcrTypeEnum;
import com.campus.runner.modules.ocr.mapper.OcrFieldMapper;
import com.campus.runner.modules.ocr.mapper.OcrJobMapper;
import com.campus.runner.modules.ocr.mapper.OcrReviewLogMapper;
import com.campus.runner.modules.ocr.mq.OcrMqEventTypeConstant;
import com.campus.runner.modules.ocr.service.AdminOcrService;
import com.campus.runner.modules.ocr.service.OcrRecognizePublishService;
import com.campus.runner.modules.ocr.support.OcrJsonUtils;
import com.campus.runner.modules.ocr.vo.OcrFieldVO;
import com.campus.runner.modules.ocr.vo.OcrJobVO;
import com.campus.runner.modules.ocr.vo.OcrStatisticsVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 后台 OCR 服务实现。
 *
 * 关键设计：
 * 1. 查询接口不加事务，直接分页查询。
 * 2. 人工复核接口使用幂等 + 行锁 + 乐观锁 + 复核日志。
 * 3. 重新执行接口不直接调用 OCR.space，只把任务置为 PENDING 并写 Outbox。
 * 4. OCR 真正识别由 RocketMQ 消费者异步完成。
 */
@Service
@RequiredArgsConstructor
public class AdminOcrServiceImpl implements AdminOcrService {

    private static final Long NOT_DELETED = 0L;

    private static final int IDEMPOTENT_EXPIRE_HOURS = 2;

    private static final String ADMIN_OCR_REVIEW_KEY_PREFIX =
            "ADMIN_OCR:REVIEW:";

    private static final String ADMIN_OCR_REPROCESS_KEY_PREFIX =
            "ADMIN_OCR:REPROCESS:";

    private final OcrJobMapper ocrJobMapper;

    private final OcrFieldMapper ocrFieldMapper;

    private final OcrReviewLogMapper ocrReviewLogMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final OcrRecognizePublishService ocrRecognizePublishService;

    private final ObjectMapper objectMapper;

    /**
     * 分页查询 OCR 任务。
     */
    @Override
    public PageResult<OcrJobVO> pageJobs(AdminOcrPageQueryDTO queryDTO) {
        getCurrentEnabledAdmin();

        AdminOcrPageQueryDTO safeQuery =
                queryDTO == null
                        ? new AdminOcrPageQueryDTO()
                        : queryDTO;

        Long pageNo =
                safeQuery.getPageNo() == null
                        ? 1L
                        : safeQuery.getPageNo();

        Long pageSize =
                safeQuery.getPageSize() == null
                        ? 10L
                        : safeQuery.getPageSize();

        if (pageNo < 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "pageNo 不能小于 1"
            );
        }

        if (pageSize < 1 || pageSize > 100) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "pageSize 必须在 1 到 100 之间"
            );
        }

        LambdaQueryWrapper<OcrJob> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(safeQuery.getJobNo())) {
            wrapper.like(
                    OcrJob::getJobNo,
                    safeQuery.getJobNo().trim()
            );
        }

        if (StringUtils.hasText(safeQuery.getOcrType())) {
            wrapper.eq(
                    OcrJob::getOcrType,
                    safeQuery.getOcrType().trim()
            );
        }

        if (StringUtils.hasText(safeQuery.getJobStatus())) {
            wrapper.eq(
                    OcrJob::getJobStatus,
                    safeQuery.getJobStatus().trim()
            );
        }

        if (StringUtils.hasText(safeQuery.getBusinessType())) {
            wrapper.eq(
                    OcrJob::getBusinessType,
                    safeQuery.getBusinessType().trim()
            );
        }

        if (safeQuery.getBusinessId() != null) {
            wrapper.eq(
                    OcrJob::getBusinessId,
                    safeQuery.getBusinessId()
            );
        }

        if (safeQuery.getSubmitUserId() != null) {
            wrapper.eq(
                    OcrJob::getSubmitUserId,
                    safeQuery.getSubmitUserId()
            );
        }

        if (safeQuery.getFileId() != null) {
            wrapper.eq(
                    OcrJob::getFileId,
                    safeQuery.getFileId()
            );
        }

        if (safeQuery.getBeginTime() != null) {
            wrapper.ge(
                    OcrJob::getCreateTime,
                    safeQuery.getBeginTime()
            );
        }

        if (safeQuery.getEndTime() != null) {
            wrapper.le(
                    OcrJob::getCreateTime,
                    safeQuery.getEndTime()
            );
        }

        wrapper.orderByDesc(
                OcrJob::getCreateTime
        );

        wrapper.orderByDesc(
                OcrJob::getId
        );

        IPage<OcrJob> page =
                ocrJobMapper.selectPage(
                        new Page<>(pageNo, pageSize),
                        wrapper
                );

        List<OcrJobVO> records =
                page.getRecords()
                        .stream()
                        .map(job -> toJobVO(
                                job,
                                false,
                                true
                        ))
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                pageNo,
                pageSize
        );
    }

    /**
     * 查询 OCR 任务详情。
     */
    @Override
    public OcrJobVO getJobDetail(Long jobId) {
        getCurrentEnabledAdmin();

        OcrJob job =
                getRequiredJob(
                        jobId
                );

        return toJobVO(
                job,
                true,
                true
        );
    }

    /**
     * 人工复核 OCR 任务。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OcrJobVO manualReview(Long jobId,
                                 AdminOcrManualReviewDTO dto) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        validateManualReviewDTO(
                jobId,
                dto
        );

        String requestHash =
                buildManualReviewRequestHash(
                        jobId,
                        dto
                );

        String idempotentKey =
                ADMIN_OCR_REVIEW_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + jobId
                        + ":"
                        + dto.getRequestId().trim();

        LocalDateTime expireTime =
                LocalDateTime.now()
                        .plusHours(IDEMPOTENT_EXPIRE_HOURS);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.OCR_MANUAL_REVIEW.getCode(),
                jobId,
                null,
                requestHash,
                expireTime,
                admin.getId(),
                OcrJobVO.class,
                () -> doManualReview(
                        jobId,
                        dto,
                        admin
                )
        );
    }

    /**
     * 后台重新执行 OCR 任务。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OcrJobVO reprocess(Long jobId,
                              AdminOcrReprocessDTO dto) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        validateReprocessDTO(
                jobId,
                dto
        );

        String requestHash =
                buildReprocessRequestHash(
                        jobId,
                        dto
                );

        String idempotentKey =
                ADMIN_OCR_REPROCESS_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + jobId
                        + ":"
                        + dto.getRequestId().trim();

        LocalDateTime expireTime =
                LocalDateTime.now()
                        .plusHours(IDEMPOTENT_EXPIRE_HOURS);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.OCR_REPROCESS.getCode(),
                jobId,
                null,
                requestHash,
                expireTime,
                admin.getId(),
                OcrJobVO.class,
                () -> doReprocess(
                        jobId,
                        dto,
                        admin
                )
        );
    }

    /**
     * OCR 统计指标。
     */
    @Override
    public OcrStatisticsVO statistics() {
        getCurrentEnabledAdmin();

        long totalCount =
                countAll();

        long todayCount =
                countToday();

        long successCount =
                countByStatus(
                        OcrJobStatusEnum.SUCCESS.getCode()
                );

        long failedCount =
                countByStatus(
                        OcrJobStatusEnum.FAILED.getCode()
                );

        long manualReviewCount =
                countByStatus(
                        OcrJobStatusEnum.MANUAL_REVIEW.getCode()
                );

        long rejectedCount =
                countByStatus(
                        OcrJobStatusEnum.REJECTED.getCode()
                );

        long processingCount =
                countByStatus(
                        OcrJobStatusEnum.PROCESSING.getCode()
                );

        OcrStatisticsVO vo =
                new OcrStatisticsVO();

        vo.setTotalCount(
                totalCount
        );

        vo.setTodayCount(
                todayCount
        );

        vo.setSuccessCount(
                successCount
        );

        vo.setFailedCount(
                failedCount
        );

        vo.setManualReviewCount(
                manualReviewCount
        );

        vo.setRejectedCount(
                rejectedCount
        );

        vo.setProcessingCount(
                processingCount
        );

        vo.setSuccessRate(
                calculateRate(
                        successCount,
                        totalCount
                )
        );

        vo.setAvgQualityScore(
                queryAvgQualityScore()
        );

        return vo;
    }

    private OcrJobVO doManualReview(Long jobId,
                                    AdminOcrManualReviewDTO dto,
                                    AdminUser admin) {

        OcrJob job =
                ocrJobMapper.selectByIdForUpdate(
                        jobId
                );

        if (job == null || isDeleted(job.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_NOT_FOUND,
                    "OCR任务不存在"
            );
        }

        if (!OcrJobStatusEnum.MANUAL_REVIEW
                .getCode()
                .equals(job.getJobStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_STATUS_NOT_ALLOWED,
                    "只有待人工复核的OCR任务允许复核"
            );
        }

        String decision =
                dto.getDecision()
                        .trim();

        String afterStatus =
                OcrReviewDecisionEnum.APPROVE
                        .getCode()
                        .equals(decision)
                        ? OcrJobStatusEnum.SUCCESS.getCode()
                        : OcrJobStatusEnum.REJECTED.getCode();

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OcrJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OcrJob::getId,
                job.getId()
        );

        wrapper.eq(
                OcrJob::getVersion,
                safeVersion(job.getVersion())
        );

        wrapper.eq(
                OcrJob::getJobStatus,
                OcrJobStatusEnum.MANUAL_REVIEW.getCode()
        );

        wrapper.set(
                OcrJob::getJobStatus,
                afterStatus
        );

        wrapper.set(
                OcrJob::getReviewAdminId,
                admin.getId()
        );

        wrapper.set(
                OcrJob::getReviewTime,
                now
        );

        wrapper.set(
                OcrJob::getReviewRemark,
                dto.getRemark().trim()
        );

        wrapper.set(
                OcrJob::getUpdateTime,
                now
        );

        wrapper.set(
                OcrJob::getUpdateUser,
                admin.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                ocrJobMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_CONCURRENT_CHANGED,
                    "OCR任务状态已发生变化，请刷新后重试"
            );
        }

        if (OcrReviewDecisionEnum.APPROVE
                .getCode()
                .equals(decision)) {

            applyManualReviewFields(
                    job.getId(),
                    dto.getCorrectedFields(),
                    admin.getId(),
                    now
            );
        }

        insertReviewLog(
                job,
                dto,
                admin,
                afterStatus,
                now
        );

        OcrJob updated =
                ocrJobMapper.selectById(
                        job.getId()
                );

        return toJobVO(
                updated,
                true,
                true
        );
    }

    private OcrJobVO doReprocess(Long jobId,
                                 AdminOcrReprocessDTO dto,
                                 AdminUser admin) {

        OcrJob job =
                ocrJobMapper.selectByIdForUpdate(
                        jobId
                );

        if (job == null || isDeleted(job.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_NOT_FOUND,
                    "OCR任务不存在"
            );
        }

        if (!OcrJobStatusEnum.canAdminReprocess(
                job.getJobStatus()
        )) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_STATUS_NOT_ALLOWED,
                    "当前OCR任务状态不允许重新执行"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OcrJob> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OcrJob::getId,
                job.getId()
        );

        wrapper.eq(
                OcrJob::getVersion,
                safeVersion(job.getVersion())
        );

        wrapper.eq(
                OcrJob::getJobStatus,
                job.getJobStatus()
        );

        wrapper.set(
                OcrJob::getJobStatus,
                OcrJobStatusEnum.PENDING.getCode()
        );

        wrapper.set(
                OcrJob::getNextRetryTime,
                null
        );

        wrapper.set(
                OcrJob::getErrorCode,
                null
        );

        wrapper.set(
                OcrJob::getErrorMessage,
                null
        );

        wrapper.set(
                OcrJob::getStartTime,
                null
        );

        wrapper.set(
                OcrJob::getFinishTime,
                null
        );

        wrapper.set(
                OcrJob::getReviewAdminId,
                null
        );

        wrapper.set(
                OcrJob::getReviewTime,
                null
        );

        wrapper.set(
                OcrJob::getReviewRemark,
                StringUtils.hasText(dto.getReason())
                        ? dto.getReason().trim()
                        : "管理员重新执行OCR任务"
        );

        wrapper.set(
                OcrJob::getUpdateTime,
                now
        );

        wrapper.set(
                OcrJob::getUpdateUser,
                admin.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                ocrJobMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_CONCURRENT_CHANGED,
                    "OCR任务状态已发生变化，请刷新后重试"
            );
        }

        OcrJob updated =
                ocrJobMapper.selectById(
                        job.getId()
                );

        ocrRecognizePublishService.publishRecognizeJob(
                updated,
                OcrMqEventTypeConstant.TRIGGER_ADMIN_REPROCESS,
                dto.getRequestId().trim(),
                admin.getId()
        );

        return toJobVO(
                updated,
                true,
                true
        );
    }

    private void applyManualReviewFields(Long jobId,
                                         List<OcrManualReviewFieldDTO> correctedFields,
                                         Long adminId,
                                         LocalDateTime now) {

        confirmAllExistingFields(
                jobId,
                adminId,
                now
        );

        if (CollectionUtils.isEmpty(correctedFields)) {
            return;
        }

        checkDuplicateCorrectedFields(
                correctedFields
        );

        int appendSortNo =
                queryMaxSortNo(jobId) + 1;

        for (OcrManualReviewFieldDTO fieldDTO : correctedFields) {
            String fieldName =
                    fieldDTO.getFieldName().trim();

            OcrField existing =
                    getFieldByName(
                            jobId,
                            fieldName
                    );

            if (existing != null) {
                updateExistingCorrectedField(
                        existing,
                        fieldDTO,
                        adminId,
                        now
                );
            } else {
                insertCorrectedField(
                        jobId,
                        fieldDTO,
                        appendSortNo++,
                        adminId,
                        now
                );
            }
        }
    }

    private void confirmAllExistingFields(Long jobId,
                                          Long adminId,
                                          LocalDateTime now) {

        LambdaUpdateWrapper<OcrField> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OcrField::getJobId,
                jobId
        );

        wrapper.set(
                OcrField::getVerified,
                1
        );

        wrapper.set(
                OcrField::getFieldStatus,
                OcrFieldStatusEnum.CONFIRMED.getCode()
        );

        wrapper.set(
                OcrField::getUpdateTime,
                now
        );

        wrapper.set(
                OcrField::getUpdateUser,
                adminId
        );

        ocrFieldMapper.update(
                null,
                wrapper
        );
    }

    private void updateExistingCorrectedField(OcrField existing,
                                              OcrManualReviewFieldDTO fieldDTO,
                                              Long adminId,
                                              LocalDateTime now) {

        LambdaUpdateWrapper<OcrField> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OcrField::getId,
                existing.getId()
        );

        wrapper.set(
                OcrField::getCorrectedValue,
                normalizeCorrectedValue(
                        fieldDTO.getCorrectedValue()
                )
        );

        wrapper.set(
                OcrField::getVerified,
                1
        );

        wrapper.set(
                OcrField::getFieldStatus,
                OcrFieldStatusEnum.CONFIRMED.getCode()
        );

        wrapper.set(
                OcrField::getUpdateTime,
                now
        );

        wrapper.set(
                OcrField::getUpdateUser,
                adminId
        );

        int rows =
                ocrFieldMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FIELD_SAVE_FAILED,
                    "OCR复核字段更新失败"
            );
        }
    }

    private void insertCorrectedField(Long jobId,
                                      OcrManualReviewFieldDTO fieldDTO,
                                      Integer sortNo,
                                      Long adminId,
                                      LocalDateTime now) {

        OcrField field =
                new OcrField();

        field.setJobId(
                jobId
        );

        field.setFieldName(
                fieldDTO.getFieldName().trim()
        );

        field.setFieldLabel(
                fieldDTO.getFieldName().trim()
        );

        field.setRawValue(null);
        field.setMaskedValue(null);

        field.setCorrectedValue(
                normalizeCorrectedValue(
                        fieldDTO.getCorrectedValue()
                )
        );

        field.setConfidence(null);
        field.setBoundingBoxJson(null);
        field.setFieldStatus(
                OcrFieldStatusEnum.CONFIRMED.getCode()
        );
        field.setCandidatesJson(null);
        field.setVerified(1);
        field.setSortNo(sortNo);

        field.setCreateTime(now);
        field.setUpdateTime(now);
        field.setCreateUser(adminId);
        field.setUpdateUser(adminId);
        field.setDeleted(0L);

        int rows =
                ocrFieldMapper.insert(
                        field
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FIELD_SAVE_FAILED,
                    "OCR复核字段保存失败"
            );
        }
    }

    private void insertReviewLog(OcrJob job,
                                 AdminOcrManualReviewDTO dto,
                                 AdminUser admin,
                                 String afterStatus,
                                 LocalDateTime now) {

        OcrReviewLog log =
                new OcrReviewLog();

        log.setJobId(
                job.getId()
        );

        log.setRequestId(
                dto.getRequestId().trim()
        );

        log.setReviewAdminId(
                admin.getId()
        );

        log.setDecision(
                dto.getDecision().trim()
        );

        log.setBeforeStatus(
                job.getJobStatus()
        );

        log.setAfterStatus(
                afterStatus
        );

        log.setCorrectedFieldsJson(
                OcrJsonUtils.toJson(
                        dto.getCorrectedFields()
                )
        );

        log.setRemark(
                dto.getRemark().trim()
        );

        log.setJobVersion(
                safeVersion(
                        job.getVersion()
                )
        );

        log.setCreateTime(now);
        log.setUpdateTime(now);
        log.setCreateUser(admin.getId());
        log.setUpdateUser(admin.getId());
        log.setDeleted(0L);

        int rows =
                ocrReviewLogMapper.insert(
                        log
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_REVIEW_LOG_SAVE_FAILED,
                    "OCR复核日志保存失败"
            );
        }
    }

    private OcrJob getRequiredJob(Long jobId) {
        if (jobId == null || jobId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR任务ID不合法"
            );
        }

        OcrJob job =
                ocrJobMapper.selectById(
                        jobId
                );

        if (job == null || isDeleted(job.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_NOT_FOUND,
                    "OCR任务不存在"
            );
        }

        return job;
    }

    private List<OcrField> queryFields(Long jobId) {
        LambdaQueryWrapper<OcrField> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OcrField::getJobId,
                jobId
        );

        wrapper.orderByAsc(
                OcrField::getSortNo
        );

        wrapper.orderByAsc(
                OcrField::getId
        );

        return ocrFieldMapper.selectList(
                wrapper
        );
    }

    private OcrField getFieldByName(Long jobId,
                                    String fieldName) {

        LambdaQueryWrapper<OcrField> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OcrField::getJobId,
                jobId
        );

        wrapper.eq(
                OcrField::getFieldName,
                fieldName
        );

        wrapper.last(
                "LIMIT 1"
        );

        return ocrFieldMapper.selectOne(
                wrapper
        );
    }

    private int queryMaxSortNo(Long jobId) {
        List<OcrField> fields =
                queryFields(
                        jobId
                );

        return fields.stream()
                .map(OcrField::getSortNo)
                .filter(item -> item != null)
                .max(Integer::compareTo)
                .orElse(0);
    }

    private long countAll() {
        LambdaQueryWrapper<OcrJob> wrapper =
                new LambdaQueryWrapper<>();

        return ocrJobMapper.selectCount(
                wrapper
        );
    }

    private long countToday() {
        LocalDateTime begin =
                LocalDate.now()
                        .atStartOfDay();

        LocalDateTime end =
                begin.plusDays(1);

        LambdaQueryWrapper<OcrJob> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.ge(
                OcrJob::getCreateTime,
                begin
        );

        wrapper.lt(
                OcrJob::getCreateTime,
                end
        );

        return ocrJobMapper.selectCount(
                wrapper
        );
    }

    private long countByStatus(String status) {
        LambdaQueryWrapper<OcrJob> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OcrJob::getJobStatus,
                status
        );

        return ocrJobMapper.selectCount(
                wrapper
        );
    }

    private BigDecimal queryAvgQualityScore() {
        QueryWrapper<OcrJob> wrapper =
                new QueryWrapper<>();

        wrapper.select(
                "AVG(quality_score)"
        );

        wrapper.eq(
                "deleted",
                0
        );

        wrapper.isNotNull(
                "quality_score"
        );

        List<Object> values =
                ocrJobMapper.selectObjs(
                        wrapper
                );

        if (CollectionUtils.isEmpty(values)
                || values.get(0) == null) {

            return BigDecimal.ZERO.setScale(
                    4,
                    RoundingMode.HALF_UP
            );
        }

        Object value =
                values.get(0);

        return new BigDecimal(
                value.toString()
        ).setScale(
                4,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal calculateRate(long numerator,
                                     long denominator) {

        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(
                    4,
                    RoundingMode.HALF_UP
            );
        }

        return BigDecimal.valueOf(numerator)
                .divide(
                        BigDecimal.valueOf(denominator),
                        4,
                        RoundingMode.HALF_UP
                );
    }

    private OcrJobVO toJobVO(OcrJob job,
                             boolean includeFields,
                             boolean adminPreviewUrl) {

        OcrJobVO vo =
                new OcrJobVO();

        vo.setJobId(
                job.getId()
        );

        vo.setJobNo(
                job.getJobNo()
        );

        vo.setRequestId(
                job.getRequestId()
        );

        vo.setOcrType(
                job.getOcrType()
        );

        vo.setOcrTypeText(
                OcrTypeEnum.getDesc(
                        job.getOcrType()
                )
        );

        vo.setBusinessType(
                job.getBusinessType()
        );

        vo.setBusinessTypeText(
                OcrBusinessTypeEnum.getDesc(
                        job.getBusinessType()
                )
        );

        vo.setBusinessId(
                job.getBusinessId()
        );

        vo.setFileId(
                job.getFileId()
        );

        if (adminPreviewUrl) {
            vo.setFilePreviewUrl(
                    "/admin-api/v1/files/"
                            + job.getFileId()
                            + "/preview"
            );
        }

        vo.setDuplicateFileDetected(
                job.getDuplicateFileDetected()
        );

        vo.setSubmitUserId(
                job.getSubmitUserId()
        );

        vo.setSubmitUserType(
                job.getSubmitUserType()
        );

        vo.setJobStatus(
                job.getJobStatus()
        );

        vo.setJobStatusText(
                OcrJobStatusEnum.getDesc(
                        job.getJobStatus()
                )
        );

        vo.setQualityScore(
                job.getQualityScore()
        );

        vo.setQualityIssuesJson(
                job.getQualityIssuesJson()
        );

        vo.setRiskLabelsJson(
                job.getRiskLabelsJson()
        );

        vo.setProvider(
                job.getProvider()
        );

        vo.setRetryCount(
                job.getRetryCount()
        );

        vo.setMaxRetryCount(
                job.getMaxRetryCount()
        );

        vo.setNextRetryTime(
                job.getNextRetryTime()
        );

        vo.setErrorCode(
                job.getErrorCode()
        );

        vo.setErrorMessage(
                job.getErrorMessage()
        );

        vo.setStartTime(
                job.getStartTime()
        );

        vo.setFinishTime(
                job.getFinishTime()
        );

        vo.setReviewAdminId(
                job.getReviewAdminId()
        );

        vo.setReviewTime(
                job.getReviewTime()
        );

        vo.setReviewRemark(
                job.getReviewRemark()
        );

        vo.setVersion(
                job.getVersion()
        );

        vo.setCreateTime(
                job.getCreateTime()
        );

        vo.setUpdateTime(
                job.getUpdateTime()
        );

        if (includeFields) {
            vo.setFields(
                    queryFields(job.getId())
                            .stream()
                            .map(this::toFieldVO)
                            .toList()
            );
        }

        return vo;
    }

    private OcrFieldVO toFieldVO(OcrField field) {
        OcrFieldVO vo =
                new OcrFieldVO();

        vo.setFieldId(
                field.getId()
        );

        vo.setFieldName(
                field.getFieldName()
        );

        vo.setFieldLabel(
                field.getFieldLabel()
        );

        vo.setRawValue(
                field.getRawValue()
        );

        vo.setMaskedValue(
                field.getMaskedValue()
        );

        vo.setCorrectedValue(
                field.getCorrectedValue()
        );

        vo.setConfidence(
                field.getConfidence()
        );

        vo.setFieldStatus(
                field.getFieldStatus()
        );

        vo.setFieldStatusText(
                OcrFieldStatusEnum.getDesc(
                        field.getFieldStatus()
                )
        );

        vo.setVerified(
                field.getVerified()
        );

        vo.setSortNo(
                field.getSortNo()
        );

        return vo;
    }

    private void validateManualReviewDTO(Long jobId,
                                         AdminOcrManualReviewDTO dto) {

        if (jobId == null || jobId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR任务ID不合法"
            );
        }

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR复核参数不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getDecision())
                || !OcrReviewDecisionEnum.isValid(
                dto.getDecision().trim()
        )) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_REVIEW_DECISION_INVALID,
                    "OCR复核决定不合法"
            );
        }

        if (!StringUtils.hasText(dto.getRemark())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "复核备注不能为空"
            );
        }

        if (!CollectionUtils.isEmpty(dto.getCorrectedFields())) {
            checkDuplicateCorrectedFields(
                    dto.getCorrectedFields()
            );
        }
    }

    private void validateReprocessDTO(Long jobId,
                                      AdminOcrReprocessDTO dto) {

        if (jobId == null || jobId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR任务ID不合法"
            );
        }

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR重新执行参数不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }
    }

    private void checkDuplicateCorrectedFields(List<OcrManualReviewFieldDTO> fields) {
        Set<String> fieldNames =
                new HashSet<>();

        for (OcrManualReviewFieldDTO field : fields) {
            if (field == null || !StringUtils.hasText(field.getFieldName())) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "复核字段名不能为空"
                );
            }

            String fieldName =
                    field.getFieldName()
                            .trim();

            if (!fieldNames.add(fieldName)) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "复核字段不能重复：" + fieldName
                );
            }
        }
    }

    private String buildManualReviewRequestHash(Long jobId,
                                                AdminOcrManualReviewDTO dto) {

        Map<String, Object> map =
                new TreeMap<>();

        map.put(
                "jobId",
                jobId
        );

        map.put(
                "requestId",
                dto.getRequestId() == null
                        ? null
                        : dto.getRequestId().trim()
        );

        map.put(
                "decision",
                dto.getDecision() == null
                        ? null
                        : dto.getDecision().trim()
        );

        map.put(
                "correctedFields",
                dto.getCorrectedFields()
        );

        map.put(
                "remark",
                dto.getRemark() == null
                        ? null
                        : dto.getRemark().trim()
        );

        return sha256Hex(
                toJson(map)
        );
    }

    private String buildReprocessRequestHash(Long jobId,
                                             AdminOcrReprocessDTO dto) {

        Map<String, Object> map =
                new TreeMap<>();

        map.put(
                "jobId",
                jobId
        );

        map.put(
                "requestId",
                dto.getRequestId() == null
                        ? null
                        : dto.getRequestId().trim()
        );

        map.put(
                "reason",
                dto.getReason() == null
                        ? null
                        : dto.getReason().trim()
        );

        return sha256Hex(
                toJson(map)
        );
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(
                    value
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "OCR请求摘要序列化失败"
            );
        }
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] bytes =
                    digest.digest(
                            value.getBytes(StandardCharsets.UTF_8)
                    );

            return HexFormat.of()
                    .formatHex(bytes);

        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "OCR请求摘要计算失败"
            );
        }
    }

    private String normalizeCorrectedValue(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private AdminUser getCurrentEnabledAdmin() {
        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long adminId =
                Long.valueOf(
                        loginId.toString()
                );

        AdminUser adminUser =
                adminUserMapper.selectById(
                        adminId
                );

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不存在"
            );
        }

        if (!Integer.valueOf(1).equals(adminUser.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员账号已禁用"
            );
        }

        return adminUser;
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}