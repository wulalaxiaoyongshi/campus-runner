package com.campus.runner.modules.log.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.log.dto.AdminAuditLogPageQueryDTO;
import com.campus.runner.modules.log.entity.AdminOperationLog;
import com.campus.runner.modules.log.enums.AdminOperationSuccessEnum;
import com.campus.runner.modules.log.mapper.AdminOperationLogMapper;
import com.campus.runner.modules.log.service.AdminAuditLogService;
import com.campus.runner.modules.log.vo.AdminAuditLogPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 管理端审计日志服务实现。
 *
 * 本类独立完成：
 * 1. 当前管理员身份校验；
 * 2. 管理员状态校验；
 * 3. 学校、校区数据范围；
 * 4. 查询参数校验；
 * 5. 审计日志分页查询；
 * 6. IP 和错误信息脱敏处理；
 * 7. VO 转换。
 *
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminAuditLogServiceImpl
        implements AdminAuditLogService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private final AdminOperationLogMapper
            adminOperationLogMapper;

    private final AdminUserMapper adminUserMapper;

    /**
     * 分页查询管理员操作日志。
     */
    @Override
    public PageResult<AdminAuditLogPageVO> pageAuditLogs(
            AdminAuditLogPageQueryDTO queryDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<AdminOperationLog> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 审计日志表本身具有 schoolId 和 campusId，
         * 可以直接使用字段做数据范围控制。
         */
        applyAuditLogDataScope(
                wrapper,
                currentAdmin,
                queryDTO
        );

        if (queryDTO.getAdminId() != null) {
            wrapper.eq(
                    AdminOperationLog::getAdminId,
                    queryDTO.getAdminId()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getAdminUsername())) {

            wrapper.like(
                    AdminOperationLog::getAdminUsername,
                    queryDTO.getAdminUsername()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getModuleName())) {

            wrapper.eq(
                    AdminOperationLog::getModuleName,
                    queryDTO.getModuleName()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getOperationType())) {

            wrapper.eq(
                    AdminOperationLog::getOperationType,
                    queryDTO.getOperationType()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getBizNo())) {

            wrapper.eq(
                    AdminOperationLog::getBizNo,
                    queryDTO.getBizNo()
            );
        }

        if (queryDTO.getSuccessFlag() != null) {
            wrapper.eq(
                    AdminOperationLog::getSuccessFlag,
                    queryDTO.getSuccessFlag()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getTraceId())) {

            wrapper.eq(
                    AdminOperationLog::getTraceId,
                    queryDTO.getTraceId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    AdminOperationLog::getOperationTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    AdminOperationLog::getOperationTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                AdminOperationLog::getOperationTime
        );

        wrapper.orderByDesc(
                AdminOperationLog::getId
        );

        Page<AdminOperationLog> page =
                adminOperationLogMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminAuditLogPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    /**
     * 获取当前有效管理员。
     */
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

    /**
     * 独立应用审计日志数据范围。
     */
    private void applyAuditLogDataScope(
            LambdaQueryWrapper<AdminOperationLog> wrapper,
            AdminUser currentAdmin,
            AdminAuditLogPageQueryDTO queryDTO) {

        if (SUPER_ADMIN_FLAG.equals(
                currentAdmin.getSuperAdminFlag())) {

            if (queryDTO.getSchoolId() != null) {
                wrapper.eq(
                        AdminOperationLog::getSchoolId,
                        queryDTO.getSchoolId()
                );
            }

            if (queryDTO.getCampusId() != null) {
                wrapper.eq(
                        AdminOperationLog::getCampusId,
                        queryDTO.getCampusId()
                );
            }

            return;
        }

        checkAdminSchoolCampus(currentAdmin);

        if (queryDTO.getSchoolId() != null
                && !Objects.equals(
                queryDTO.getSchoolId(),
                currentAdmin.getSchoolId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他学校的审计日志"
            );
        }

        if (queryDTO.getCampusId() != null
                && !Objects.equals(
                queryDTO.getCampusId(),
                currentAdmin.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他校区的审计日志"
            );
        }

        wrapper.eq(
                AdminOperationLog::getSchoolId,
                currentAdmin.getSchoolId()
        );

        wrapper.eq(
                AdminOperationLog::getCampusId,
                currentAdmin.getCampusId()
        );
    }

    private void normalizeQuery(
            AdminAuditLogPageQueryDTO queryDTO) {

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

        queryDTO.setAdminUsername(
                trimToNull(queryDTO.getAdminUsername())
        );

        queryDTO.setModuleName(
                trimToNull(queryDTO.getModuleName())
        );

        queryDTO.setOperationType(
                trimToNull(queryDTO.getOperationType())
        );

        queryDTO.setBizNo(
                trimToNull(queryDTO.getBizNo())
        );

        queryDTO.setTraceId(
                trimToNull(queryDTO.getTraceId())
        );
    }

    private void validateQuery(
            AdminAuditLogPageQueryDTO queryDTO) {

        validatePositiveId(
                queryDTO.getSchoolId(),
                "学校ID"
        );

        validatePositiveId(
                queryDTO.getCampusId(),
                "校区ID"
        );

        validatePositiveId(
                queryDTO.getAdminId(),
                "管理员ID"
        );

        if (queryDTO.getSuccessFlag() != null
                && !AdminOperationSuccessEnum.isValid(
                queryDTO.getSuccessFlag())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "操作结果状态不合法"
            );
        }

        validateTimeRange(
                queryDTO.getBeginTime(),
                queryDTO.getEndTime()
        );
    }

    private AdminAuditLogPageVO toPageVO(
            AdminOperationLog log) {

        return AdminAuditLogPageVO.builder()
                .logId(log.getId())
                .schoolId(log.getSchoolId())
                .campusId(log.getCampusId())
                .adminId(log.getAdminId())
                .adminUsername(log.getAdminUsername())
                .moduleName(log.getModuleName())
                .operationType(log.getOperationType())
                .bizId(log.getBizId())
                .bizNo(log.getBizNo())
                .requestMethod(log.getRequestMethod())
                .requestUri(
                        truncate(log.getRequestUri(), 512)
                )
                .requestIpMasked(
                        maskIp(log.getRequestIp())
                )
                .successFlag(log.getSuccessFlag())
                .successFlagText(
                        successFlagText(log.getSuccessFlag())
                )
                .errorMessage(
                        sanitizeText(log.getErrorMsg(), 500)
                )
                .traceId(log.getTraceId())
                .operationTime(log.getOperationTime())
                .build();
    }

    private String successFlagText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (AdminOperationSuccessEnum item
                : AdminOperationSuccessEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private void checkAdminSchoolCampus(
            AdminUser admin) {

        if (admin.getSchoolId() == null
                || admin.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }
    }

    private void validatePositiveId(
            Long value,
            String fieldName) {

        if (value != null && value <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName + "不合法"
            );
        }
    }

    private void validateTimeRange(
            java.time.LocalDateTime beginTime,
            java.time.LocalDateTime endTime) {

        if (beginTime != null
                && endTime != null
                && beginTime.isAfter(endTime)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private String maskIp(String ip) {

        if (!StringUtils.hasText(ip)) {
            return null;
        }

        String value = ip.trim();

        /*
         * IPv4：隐藏最后一段。
         */
        if (value.matches(
                "^\\d{1,3}(\\.\\d{1,3}){3}$")) {

            int lastDot = value.lastIndexOf('.');

            return value.substring(0, lastDot)
                    + ".*";
        }

        /*
         * IPv6：保留前两段和最后一段。
         */
        if (value.contains(":")) {

            String[] parts = value.split(":");

            if (parts.length <= 3) {
                return value;
            }

            return parts[0]
                    + ":"
                    + parts[1]
                    + ":****:"
                    + parts[parts.length - 1];
        }

        return truncate(value, 64);
    }

    private String sanitizeText(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        /*
         * 清理换行和制表符，避免后台表格被撑开。
         */
        String sanitized = value
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .trim();

        return truncate(sanitized, maxLength);
    }

    private String truncate(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        String normalized = value.trim();

        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(0, maxLength);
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