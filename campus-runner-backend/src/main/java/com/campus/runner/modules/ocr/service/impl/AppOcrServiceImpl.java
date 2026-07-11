package com.campus.runner.modules.ocr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.enums.FileStatusEnum;
import com.campus.runner.modules.file.enums.FileUploaderTypeEnum;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.ocr.dto.AppOcrCreateJobDTO;
import com.campus.runner.modules.ocr.dto.AppOcrRetryDTO;
import com.campus.runner.modules.ocr.entity.OcrField;
import com.campus.runner.modules.ocr.entity.OcrJob;
import com.campus.runner.modules.ocr.enums.OcrBusinessTypeEnum;
import com.campus.runner.modules.ocr.enums.OcrFieldStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrJobStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrSubmitUserTypeEnum;
import com.campus.runner.modules.ocr.enums.OcrTypeEnum;
import com.campus.runner.modules.ocr.mapper.OcrFieldMapper;
import com.campus.runner.modules.ocr.mapper.OcrJobMapper;
import com.campus.runner.modules.ocr.mq.OcrMqEventTypeConstant;
import com.campus.runner.modules.ocr.service.AppOcrService;
import com.campus.runner.modules.ocr.service.OcrRecognizePublishService;
import com.campus.runner.modules.ocr.support.OcrJobNoGenerator;
import com.campus.runner.modules.ocr.vo.OcrFieldVO;
import com.campus.runner.modules.ocr.vo.OcrJobVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 小程序 OCR 服务实现。
 *
 * 关键设计：
 * 1. App 写接口使用 requestId + requestHash 做幂等。
 * 2. 创建任务只写 ocr_job 和 outbox_event。
 * 3. OCR.space 识别在 RocketMQ 消费者中异步执行。
 * 4. 查询详情只允许当前提交用户访问，防止越权查看学生证、凭证等隐私信息。
 */
@Service
@RequiredArgsConstructor
public class AppOcrServiceImpl implements AppOcrService {

    private static final Long NOT_DELETED = 0L;

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    /**
     * 未绑定文件状态值。
     *
     * file_resource.bind_status:
     * 0 未绑定业务
     * 1 已绑定业务
     */
    private static final Integer FILE_BIND_STATUS_UNBOUND = 0;

    private static final Integer FILE_BIND_STATUS_BOUND = 1;

    private static final int IDEMPOTENT_EXPIRE_HOURS = 2;

    private static final String APP_OCR_CREATE_KEY_PREFIX =
            "APP_OCR:CREATE:";

    private static final String APP_OCR_RETRY_KEY_PREFIX =
            "APP_OCR:RETRY:";

    private final OcrJobMapper ocrJobMapper;

    private final OcrFieldMapper ocrFieldMapper;

    private final FileResourceMapper fileResourceMapper;

    private final SysUserMapper sysUserMapper;

    private final IdempotentService idempotentService;

    private final OcrRecognizePublishService ocrRecognizePublishService;

    private final ObjectMapper objectMapper;

    /**
     * 创建 OCR 任务。
     *
     * 业务流程：
     * 1. 获取当前小程序用户。
     * 2. 校验用户状态。
     * 3. 校验 OCR 类型、业务类型、文件归属。
     * 4. 使用 requestId 做幂等。
     * 5. 插入 ocr_job，状态 PENDING。
     * 6. 将文件标记为已绑定，避免临时文件过期。
     * 7. 写入 outbox_event。
     * 8. 返回 PENDING 任务给前端。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OcrJobVO createJob(AppOcrCreateJobDTO dto) {
        Long userId = getCurrentAppUserId();
        SysUser user = getEnabledAppUser(userId);

        validateCreateDTO(dto);

        String businessType =
                normalizeBusinessType(
                        dto.getBusinessType()
                );

        String requestHash =
                buildCreateRequestHash(
                        dto,
                        businessType
                );

        String idempotentKey =
                APP_OCR_CREATE_KEY_PREFIX
                        + userId
                        + ":"
                        + dto.getRequestId().trim();

        LocalDateTime expireTime =
                LocalDateTime.now()
                        .plusHours(IDEMPOTENT_EXPIRE_HOURS);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.OCR_JOB_CREATE.getCode(),
                dto.getFileId(),
                null,
                requestHash,
                expireTime,
                userId,
                OcrJobVO.class,
                () -> doCreateJob(
                        dto,
                        businessType,
                        user
                )
        );
    }

    /**
     * 查询我的 OCR 任务详情。
     */
    @Override
    public OcrJobVO getMyJobDetail(Long jobId) {
        Long userId = getCurrentAppUserId();
        getEnabledAppUser(userId);

        OcrJob job =
                getMyRequiredJob(
                        jobId,
                        userId
                );

        return toJobVO(
                job,
                true,
                true
        );
    }

    /**
     * 重试失败 OCR 任务。
     *
     * 注意：
     * 这里只把任务重新置为 PENDING 并写 Outbox。
     * 真正 OCR 识别仍然由 MQ 消费者异步完成。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OcrJobVO retryFailedJob(Long jobId, AppOcrRetryDTO dto) {
        Long userId = getCurrentAppUserId();
        getEnabledAppUser(userId);

        validateRetryDTO(jobId, dto);

        String requestHash =
                buildRetryRequestHash(
                        jobId,
                        dto
                );

        String idempotentKey =
                APP_OCR_RETRY_KEY_PREFIX
                        + userId
                        + ":"
                        + jobId
                        + ":"
                        + dto.getRequestId().trim();

        LocalDateTime expireTime =
                LocalDateTime.now()
                        .plusHours(IDEMPOTENT_EXPIRE_HOURS);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.OCR_JOB_RETRY.getCode(),
                jobId,
                null,
                requestHash,
                expireTime,
                userId,
                OcrJobVO.class,
                () -> doRetryFailedJob(
                        jobId,
                        dto,
                        userId
                )
        );
    }

    private OcrJobVO doCreateJob(AppOcrCreateJobDTO dto,
                                 String businessType,
                                 SysUser user) {

        FileResource fileResource =
                getValidAppFileForOcr(
                        dto.getFileId(),
                        user.getId()
                );

        LocalDateTime now =
                LocalDateTime.now();

        OcrJob job =
                new OcrJob();

        job.setSchoolId(
                user.getSchoolId() == null
                        ? DEFAULT_SCHOOL_ID
                        : user.getSchoolId()
        );

        job.setCampusId(
                user.getCampusId() == null
                        ? DEFAULT_CAMPUS_ID
                        : user.getCampusId()
        );

        job.setJobNo(
                generateUniqueJobNo()
        );

        job.setRequestId(
                dto.getRequestId().trim()
        );

        job.setOcrType(
                dto.getOcrType().trim()
        );

        job.setBusinessType(
                businessType
        );

        job.setBusinessId(
                dto.getBusinessId()
        );

        job.setFileId(
                fileResource.getId()
        );

        job.setFileSha256(
                fileResource.getFileSha256()
        );

        job.setDuplicateFileDetected(
                existsDuplicateFileJob(
                        user.getId(),
                        dto.getOcrType().trim(),
                        fileResource.getFileSha256()
                )
                        ? 1
                        : 0
        );

        job.setSubmitUserId(
                user.getId()
        );

        job.setSubmitUserType(
                OcrSubmitUserTypeEnum.APP_USER.getCode()
        );

        job.setJobStatus(
                OcrJobStatusEnum.PENDING.getCode()
        );

        job.setQualityScore(null);
        job.setQualityIssuesJson(null);
        job.setRiskLabelsJson(null);

        job.setProvider(null);
        job.setProviderRequestId(null);
        job.setProviderRawResponse(null);

        job.setRetryCount(0);
        job.setMaxRetryCount(3);
        job.setNextRetryTime(null);

        job.setErrorCode(null);
        job.setErrorMessage(null);

        job.setStartTime(null);
        job.setFinishTime(null);

        job.setReviewAdminId(null);
        job.setReviewTime(null);
        job.setReviewRemark(null);

        job.setVersion(0);

        job.setCreateTime(now);
        job.setUpdateTime(now);
        job.setCreateUser(user.getId());
        job.setUpdateUser(user.getId());
        job.setDeleted(0L);

        try {
            int rows =
                    ocrJobMapper.insert(job);

            if (rows != 1 || job.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "OCR任务保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_EXISTS,
                    "OCR任务已存在，请勿重复提交"
            );
        }

        markFileBoundIfNecessary(
                fileResource,
                user.getId(),
                now
        );

        ocrRecognizePublishService.publishRecognizeJob(
                job,
                OcrMqEventTypeConstant.TRIGGER_CREATE,
                dto.getRequestId().trim(),
                user.getId()
        );

        return toJobVO(
                job,
                false,
                true
        );
    }

    private OcrJobVO doRetryFailedJob(Long jobId,
                                      AppOcrRetryDTO dto,
                                      Long userId) {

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

        checkJobBelongsToCurrentUser(
                job,
                userId
        );

        if (!OcrJobStatusEnum.FAILED
                .getCode()
                .equals(job.getJobStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_STATUS_NOT_ALLOWED,
                    "只有识别失败的OCR任务允许重试"
            );
        }

        int retryCount =
                job.getRetryCount() == null
                        ? 0
                        : job.getRetryCount();

        int maxRetryCount =
                job.getMaxRetryCount() == null
                        ? 3
                        : job.getMaxRetryCount();

        if (retryCount >= maxRetryCount) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_RETRY_LIMIT_EXCEEDED,
                    "OCR任务重试次数已达上限"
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
                OcrJobStatusEnum.FAILED.getCode()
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
                OcrJob::getUpdateTime,
                now
        );

        wrapper.set(
                OcrJob::getUpdateUser,
                userId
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
                    "OCR任务状态已变化，请刷新后重试"
            );
        }

        OcrJob updated =
                ocrJobMapper.selectById(
                        job.getId()
                );

        ocrRecognizePublishService.publishRecognizeJob(
                updated,
                OcrMqEventTypeConstant.TRIGGER_APP_RETRY,
                dto.getRequestId().trim(),
                userId
        );

        return toJobVO(
                updated,
                true,
                true
        );
    }

    private FileResource getValidAppFileForOcr(Long fileId,
                                               Long userId) {

        if (fileId == null || fileId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件ID不合法"
            );
        }

        FileResource fileResource =
                fileResourceMapper.selectById(
                        fileId
                );

        if (fileResource == null || isDeleted(fileResource.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件不存在"
            );
        }

        if (!FileStatusEnum.NORMAL
                .getCode()
                .equals(fileResource.getFileStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件已被禁用"
            );
        }

        boolean owner =
                FileUploaderTypeEnum.APP_USER
                        .getCode()
                        .equals(fileResource.getUploaderType())
                        && userId.equals(fileResource.getUploaderId());

        if (!owner) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_FORBIDDEN,
                    "无权使用该文件创建OCR任务"
            );
        }

        checkFileNotExpired(
                fileResource
        );

        validateFileExtForOcr(
                fileResource
        );

        return fileResource;
    }

    private void checkFileNotExpired(FileResource fileResource) {
        boolean unbound =
                FILE_BIND_STATUS_UNBOUND.equals(
                        fileResource.getBindStatus()
                );

        boolean expired =
                fileResource.getExpireTime() != null
                        && fileResource.getExpireTime()
                        .isBefore(LocalDateTime.now());

        if (unbound && expired) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件已过期，请重新上传"
            );
        }
    }

    private void validateFileExtForOcr(FileResource fileResource) {
        String fileExt =
                fileResource.getFileExt();

        if (!StringUtils.hasText(fileExt)) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件扩展名为空"
            );
        }

        String lowerExt =
                fileExt.trim()
                        .toLowerCase();

        boolean allowed =
                "jpg".equals(lowerExt)
                        || "jpeg".equals(lowerExt)
                        || "png".equals(lowerExt)
                        || "webp".equals(lowerExt)
                        || "pdf".equals(lowerExt);

        if (!allowed) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR仅支持 jpg、jpeg、png、webp、pdf 文件"
            );
        }
    }

    private void markFileBoundIfNecessary(FileResource fileResource,
                                          Long userId,
                                          LocalDateTime now) {

        if (!FILE_BIND_STATUS_UNBOUND
                .equals(fileResource.getBindStatus())) {

            return;
        }

        LambdaUpdateWrapper<FileResource> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                FileResource::getId,
                fileResource.getId()
        );

        wrapper.eq(
                FileResource::getUploaderType,
                FileUploaderTypeEnum.APP_USER.getCode()
        );

        wrapper.eq(
                FileResource::getUploaderId,
                userId
        );

        wrapper.eq(
                FileResource::getBindStatus,
                FILE_BIND_STATUS_UNBOUND
        );

        wrapper.set(
                FileResource::getBindStatus,
                FILE_BIND_STATUS_BOUND
        );

        /*
         * 文件被 OCR 任务绑定后，不再作为临时文件过期。
         * 否则 MQ 还没消费，文件可能被清理。
         */
        wrapper.set(
                FileResource::getExpireTime,
                null
        );

        wrapper.set(
                FileResource::getUpdateTime,
                now
        );

        wrapper.set(
                FileResource::getUpdateUser,
                userId
        );

        fileResourceMapper.update(
                null,
                wrapper
        );
    }

    private OcrJob getMyRequiredJob(Long jobId,
                                    Long userId) {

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

        checkJobBelongsToCurrentUser(
                job,
                userId
        );

        return job;
    }

    private void checkJobBelongsToCurrentUser(OcrJob job,
                                              Long userId) {

        boolean belongs =
                OcrSubmitUserTypeEnum.APP_USER
                        .getCode()
                        .equals(job.getSubmitUserType())
                        && userId.equals(job.getSubmitUserId());

        if (!belongs) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_JOB_FORBIDDEN,
                    "无权访问该OCR任务"
            );
        }
    }

    private boolean existsDuplicateFileJob(Long userId,
                                           String ocrType,
                                           String fileSha256) {

        if (!StringUtils.hasText(fileSha256)) {
            return false;
        }

        LambdaQueryWrapper<OcrJob> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OcrJob::getSubmitUserType,
                OcrSubmitUserTypeEnum.APP_USER.getCode()
        );

        wrapper.eq(
                OcrJob::getSubmitUserId,
                userId
        );

        wrapper.eq(
                OcrJob::getOcrType,
                ocrType
        );

        wrapper.eq(
                OcrJob::getFileSha256,
                fileSha256
        );

        wrapper.ne(
                OcrJob::getJobStatus,
                OcrJobStatusEnum.FAILED.getCode()
        );

        wrapper.last(
                "LIMIT 1"
        );

        return ocrJobMapper.selectOne(wrapper) != null;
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

    private OcrJobVO toJobVO(OcrJob job,
                             boolean includeFields,
                             boolean appPreviewUrl) {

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

        if (appPreviewUrl) {
            vo.setFilePreviewUrl(
                    "/app-api/v1/files/"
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

    private void validateCreateDTO(AppOcrCreateJobDTO dto) {
        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR创建参数不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getOcrType())
                || !OcrTypeEnum.isValid(dto.getOcrType().trim())) {

            throw new BusinessException(
                    ErrorCodeEnum.OCR_TYPE_INVALID,
                    "OCR类型不合法"
            );
        }

        if (dto.getFileId() == null || dto.getFileId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件ID不合法"
            );
        }

        String businessType =
                normalizeBusinessType(
                        dto.getBusinessType()
                );

        if (!OcrBusinessTypeEnum.isValid(businessType)) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_BUSINESS_TYPE_INVALID,
                    "OCR业务类型不合法"
            );
        }
    }

    private void validateRetryDTO(Long jobId,
                                  AppOcrRetryDTO dto) {

        if (jobId == null || jobId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR任务ID不合法"
            );
        }

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR重试参数不能为空"
            );
        }

        if (!StringUtils.hasText(dto.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }
    }

    private String normalizeBusinessType(String businessType) {
        if (!StringUtils.hasText(businessType)) {
            return OcrBusinessTypeEnum.OTHER.getCode();
        }

        return businessType.trim();
    }

    private String buildCreateRequestHash(AppOcrCreateJobDTO dto,
                                          String businessType) {

        Map<String, Object> map =
                new TreeMap<>();

        map.put(
                "requestId",
                dto.getRequestId() == null
                        ? null
                        : dto.getRequestId().trim()
        );

        map.put(
                "ocrType",
                dto.getOcrType() == null
                        ? null
                        : dto.getOcrType().trim()
        );

        map.put(
                "businessType",
                businessType
        );

        map.put(
                "businessId",
                dto.getBusinessId()
        );

        map.put(
                "fileId",
                dto.getFileId()
        );

        return sha256Hex(
                toJson(map)
        );
    }

    private String buildRetryRequestHash(Long jobId,
                                         AppOcrRetryDTO dto) {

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

    private String generateUniqueJobNo() {
        for (int i = 0; i < 5; i++) {
            String jobNo =
                    OcrJobNoGenerator.generate();

            LambdaQueryWrapper<OcrJob> wrapper =
                    new LambdaQueryWrapper<>();

            wrapper.eq(
                    OcrJob::getJobNo,
                    jobNo
            );

            wrapper.last(
                    "LIMIT 1"
            );

            if (ocrJobMapper.selectOne(wrapper) == null) {
                return jobNo;
            }
        }

        throw new BusinessException(
                ErrorCodeEnum.SYSTEM_ERROR,
                "OCR任务编号生成失败"
        );
    }

    private Long getCurrentAppUserId() {
        Object loginId =
                StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        return Long.valueOf(
                loginId.toString()
        );
    }

    private SysUser getEnabledAppUser(Long userId) {
        SysUser user =
                sysUserMapper.selectById(
                        userId
                );

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND,
                    "小程序用户不存在"
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED,
                    "用户已被禁用"
            );
        }

        return user;
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}