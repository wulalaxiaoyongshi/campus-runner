package com.campus.runner.modules.idempotent.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.dto.AdminIdempotentPageQueryDTO;
import com.campus.runner.modules.idempotent.entity.IdempotentRecord;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.enums.IdempotentProcessStatusEnum;
import com.campus.runner.modules.idempotent.mapper.IdempotentRecordMapper;
import com.campus.runner.modules.idempotent.service.AdminIdempotentService;
import com.campus.runner.modules.idempotent.vo.AdminIdempotentPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端幂等记录查询服务。
 *
 * 安全规则：
 *
 * 1. idempotent_record 没有 school_id、campus_id；
 * 2. 不同学校的数据无法可靠区分；
 * 3. 因此当前版本只允许超级管理员查询；
 * 4. 即使普通管理员拥有权限码，也会被业务层拒绝；
 * 5. 不返回 requestHash；
 * 6. 不返回 responseBody；
 * 7. 幂等键进行部分脱敏。
 *
 * 本类独立完成管理员校验、参数校验、分页和 VO 转换，
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminIdempotentServiceImpl
        implements AdminIdempotentService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    /**
     * 处理中超过 5 分钟，标记为疑似超时。
     *
     * 这里只用于查询标记，不会自动修改数据库状态。
     */
    private static final long PROCESSING_TIMEOUT_MINUTES = 5L;

    private final IdempotentRecordMapper
            idempotentRecordMapper;

    private final AdminUserMapper adminUserMapper;

    @Override
    public PageResult<AdminIdempotentPageVO>
    pageIdempotentRecords(
            AdminIdempotentPageQueryDTO queryDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        /*
         * 幂等表没有学校和校区字段，
         * 暂时只允许超级管理员查看。
         */
        checkSuperAdmin(currentAdmin);

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<IdempotentRecord> wrapper =
                new LambdaQueryWrapper<>();

        if (queryDTO.getBizType() != null) {
            wrapper.eq(
                    IdempotentRecord::getBizType,
                    queryDTO.getBizType()
            );
        }

        if (queryDTO.getBizId() != null) {
            wrapper.eq(
                    IdempotentRecord::getBizId,
                    queryDTO.getBizId()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getBizNo())) {

            wrapper.eq(
                    IdempotentRecord::getBizNo,
                    queryDTO.getBizNo()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getIdempotentKey())) {

            wrapper.like(
                    IdempotentRecord::getIdempotentKey,
                    queryDTO.getIdempotentKey()
            );
        }

        if (queryDTO.getProcessStatus() != null) {
            wrapper.eq(
                    IdempotentRecord::getProcessStatus,
                    queryDTO.getProcessStatus()
            );
        }

        /*
         * 只查询处理超时的记录。
         */
        if (Boolean.TRUE.equals(
                queryDTO.getOnlyTimeoutProcessing())) {

            wrapper.eq(
                    IdempotentRecord::getProcessStatus,
                    IdempotentProcessStatusEnum
                            .PROCESSING
                            .getCode()
            );

            wrapper.le(
                    IdempotentRecord::getUpdateTime,
                    LocalDateTime.now()
                            .minusMinutes(
                                    PROCESSING_TIMEOUT_MINUTES
                            )
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    IdempotentRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    IdempotentRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                IdempotentRecord::getCreateTime
        );

        wrapper.orderByDesc(
                IdempotentRecord::getId
        );

        Page<IdempotentRecord> page =
                idempotentRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        LocalDateTime timeoutBoundary =
                LocalDateTime.now()
                        .minusMinutes(
                                PROCESSING_TIMEOUT_MINUTES
                        );

        List<AdminIdempotentPageVO> records =
                page.getRecords()
                        .stream()
                        .map(record ->
                                toPageVO(
                                        record,
                                        timeoutBoundary
                                )
                        )
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    private AdminUser getCurrentEnabledAdmin() {

        StpKit.ADMIN.checkLogin();

        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        Long adminId;

        try {
            adminId = Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录身份不合法"
            );
        }

        AdminUser admin =
                adminUserMapper.selectById(adminId);

        if (admin == null
                || isDeleted(admin.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                admin.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "管理员账号已被禁用"
            );
        }

        return admin;
    }

    private void checkSuperAdmin(
            AdminUser admin) {

        if (!SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "幂等记录包含跨学校业务信息，仅超级管理员可查看"
            );
        }
    }

    private void normalizeQuery(
            AdminIdempotentPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "查询参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }

        queryDTO.setBizNo(
                trimToNull(queryDTO.getBizNo())
        );

        queryDTO.setIdempotentKey(
                trimToNull(queryDTO.getIdempotentKey())
        );
    }

    private void validateQuery(
            AdminIdempotentPageQueryDTO queryDTO) {

        if (queryDTO.getBizId() != null
                && queryDTO.getBizId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "业务ID不合法"
            );
        }

        if (queryDTO.getBizType() != null
                && !isValidBizType(
                queryDTO.getBizType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "幂等业务类型不合法"
            );
        }

        if (queryDTO.getProcessStatus() != null
                && !isValidProcessStatus(
                queryDTO.getProcessStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "幂等处理状态不合法"
            );
        }

        /*
         * 查询超时处理中记录时，
         * processStatus 不能指定成成功或失败。
         */
        if (Boolean.TRUE.equals(
                queryDTO.getOnlyTimeoutProcessing())
                && queryDTO.getProcessStatus() != null
                && !IdempotentProcessStatusEnum
                .PROCESSING
                .getCode()
                .equals(queryDTO.getProcessStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "查询超时处理中记录时，processStatus只能为空或等于0"
            );
        }

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private AdminIdempotentPageVO toPageVO(
            IdempotentRecord record,
            LocalDateTime timeoutBoundary) {

        boolean timeoutProcessing =
                IdempotentProcessStatusEnum
                        .PROCESSING
                        .getCode()
                        .equals(record.getProcessStatus())
                        && record.getUpdateTime() != null
                        && record.getUpdateTime()
                        .isBefore(timeoutBoundary);

        return AdminIdempotentPageVO.builder()
                .recordId(record.getId())
                .idempotentKey(
                        maskIdempotentKey(
                                record.getIdempotentKey()
                        )
                )
                .bizType(record.getBizType())
                .bizTypeText(
                        bizTypeText(record.getBizType())
                )
                .bizId(record.getBizId())
                .bizNo(record.getBizNo())
                .processStatus(record.getProcessStatus())
                .processStatusText(
                        processStatusText(
                                record.getProcessStatus()
                        )
                )
                .timeoutProcessing(timeoutProcessing)
                .expireTime(record.getExpireTime())
                .createTime(record.getCreateTime())
                .updateTime(record.getUpdateTime())
                .build();
    }

    /**
     * 幂等键脱敏。
     *
     * 保留前部业务类型和末尾少量字符，
     * 避免完整 requestId 暴露。
     */
    private String maskIdempotentKey(
            String key) {

        if (!StringUtils.hasText(key)) {
            return null;
        }

        String value = key.trim();

        if (value.length() <= 12) {
            return "****";
        }

        int prefixLength =
                Math.min(24, value.length() - 8);

        return value.substring(0, prefixLength)
                + "****"
                + value.substring(value.length() - 8);
    }

    private boolean isValidBizType(
            Integer value) {

        for (IdempotentBizTypeEnum item
                : IdempotentBizTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private boolean isValidProcessStatus(
            Integer value) {

        for (IdempotentProcessStatusEnum item
                : IdempotentProcessStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private String bizTypeText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (IdempotentBizTypeEnum item
                : IdempotentBizTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String processStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (IdempotentProcessStatusEnum item
                : IdempotentProcessStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String trimToNull(String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}