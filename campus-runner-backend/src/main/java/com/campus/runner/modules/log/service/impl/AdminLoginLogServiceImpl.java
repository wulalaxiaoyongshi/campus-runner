package com.campus.runner.modules.log.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.log.dto.AdminLoginLogPageQueryDTO;
import com.campus.runner.modules.log.entity.LoginLog;
import com.campus.runner.modules.log.enums.LoginStatusEnum;
import com.campus.runner.modules.log.enums.LoginUserTypeEnum;
import com.campus.runner.modules.log.mapper.LoginLogMapper;
import com.campus.runner.modules.log.service.AdminLoginLogService;
import com.campus.runner.modules.log.vo.AdminLoginLogPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 管理端登录日志服务实现。
 *
 * 本类独立完成：
 * 1. 当前管理员校验；
 * 2. 登录日志查询条件校验；
 * 3. 学校、校区数据范围计算；
 * 4. 登录日志分页查询；
 * 5. 登录账号、IP、User-Agent 脱敏；
 * 6. VO 转换。
 *
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminLoginLogServiceImpl
        implements AdminLoginLogService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private final LoginLogMapper loginLogMapper;

    private final AdminUserMapper adminUserMapper;

    @Override
    public PageResult<AdminLoginLogPageVO> pageLoginLogs(
            AdminLoginLogPageQueryDTO queryDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        /*
         * 计算当前请求最终使用的数据范围。
         *
         * 超级管理员：
         * 可以不指定范围，也可以按学校、校区筛选。
         *
         * 普通管理员：
         * 强制使用自己的学校、校区。
         */
        LoginLogScope scope =
                resolveDataScope(
                        currentAdmin,
                        queryDTO
                );

        Page<LoginLog> page =
                new Page<>(
                        queryDTO.getPageNo(),
                        queryDTO.getPageSize()
                );

        IPage<LoginLog> resultPage =
                loginLogMapper.selectAdminLoginLogPage(
                        page,
                        queryDTO,
                        scope.schoolId(),
                        scope.campusId()
                );

        List<AdminLoginLogPageVO> records =
                resultPage.getRecords()
                        .stream()
                        .map(this::toPageVO)
                        .toList();

        return PageResult.of(
                records,
                resultPage.getTotal(),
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

    private LoginLogScope resolveDataScope(
            AdminUser currentAdmin,
            AdminLoginLogPageQueryDTO queryDTO) {

        if (SUPER_ADMIN_FLAG.equals(
                currentAdmin.getSuperAdminFlag())) {

            return new LoginLogScope(
                    queryDTO.getSchoolId(),
                    queryDTO.getCampusId()
            );
        }

        if (currentAdmin.getSchoolId() == null
                || currentAdmin.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }

        if (queryDTO.getSchoolId() != null
                && !Objects.equals(
                queryDTO.getSchoolId(),
                currentAdmin.getSchoolId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他学校的登录日志"
            );
        }

        if (queryDTO.getCampusId() != null
                && !Objects.equals(
                queryDTO.getCampusId(),
                currentAdmin.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他校区的登录日志"
            );
        }

        return new LoginLogScope(
                currentAdmin.getSchoolId(),
                currentAdmin.getCampusId()
        );
    }

    private void normalizeQuery(
            AdminLoginLogPageQueryDTO queryDTO) {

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

        queryDTO.setLoginAccount(
                trimToNull(queryDTO.getLoginAccount())
        );

        queryDTO.setLoginIp(
                trimToNull(queryDTO.getLoginIp())
        );

        queryDTO.setTraceId(
                trimToNull(queryDTO.getTraceId())
        );
    }

    private void validateQuery(
            AdminLoginLogPageQueryDTO queryDTO) {

        validatePositiveId(
                queryDTO.getSchoolId(),
                "学校ID"
        );

        validatePositiveId(
                queryDTO.getCampusId(),
                "校区ID"
        );

        validatePositiveId(
                queryDTO.getLoginUserId(),
                "登录用户ID"
        );

        if (queryDTO.getLoginUserType() != null
                && !LoginUserTypeEnum.isValid(
                queryDTO.getLoginUserType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "登录用户类型不合法"
            );
        }

        if (queryDTO.getLoginStatus() != null
                && !LoginStatusEnum.isValid(
                queryDTO.getLoginStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "登录状态不合法"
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

    private AdminLoginLogPageVO toPageVO(
            LoginLog log) {

        return AdminLoginLogPageVO.builder()
                .logId(log.getId())
                .loginUserId(log.getLoginUserId())
                .loginUserType(log.getLoginUserType())
                .loginUserTypeText(
                        loginUserTypeText(
                                log.getLoginUserType()
                        )
                )
                .loginAccount(
                        maskLoginAccount(
                                log.getLoginAccount(),
                                log.getLoginUserType()
                        )
                )
                .loginIpMasked(
                        maskIp(log.getLoginIp())
                )
                .loginDevice(
                        sanitizeText(
                                log.getLoginDevice(),
                                120
                        )
                )
                .userAgentSummary(
                        sanitizeText(
                                log.getUserAgent(),
                                180
                        )
                )
                .loginStatus(log.getLoginStatus())
                .loginStatusText(
                        loginStatusText(
                                log.getLoginStatus()
                        )
                )
                .failReason(
                        sanitizeText(
                                log.getFailReason(),
                                255
                        )
                )
                .traceId(log.getTraceId())
                .loginTime(log.getLoginTime())
                .build();
    }

    private String maskLoginAccount(
            String account,
            Integer userType) {

        if (!StringUtils.hasText(account)) {
            return null;
        }

        String value = account.trim();

        /*
         * 管理员用户名允许后台正常显示。
         */
        if (LoginUserTypeEnum.ADMIN
                .getCode()
                .equals(userType)) {

            return value;
        }

        /*
         * 小程序账号按脱敏规则显示。
         */
        if (value.length() <= 6) {
            return "***";
        }

        return value.substring(0, 3)
                + "****"
                + value.substring(value.length() - 3);
    }

    private String maskIp(String ip) {

        if (!StringUtils.hasText(ip)) {
            return null;
        }

        String value = ip.trim();

        if (value.matches(
                "^\\d{1,3}(\\.\\d{1,3}){3}$")) {

            int lastDot = value.lastIndexOf('.');

            return value.substring(0, lastDot)
                    + ".*";
        }

        if (value.contains(":")) {

            String[] parts = value.split(":");

            if (parts.length > 3) {
                return parts[0]
                        + ":"
                        + parts[1]
                        + ":****:"
                        + parts[parts.length - 1];
            }
        }

        return sanitizeText(value, 64);
    }

    private String loginUserTypeText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (LoginUserTypeEnum item
                : LoginUserTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String loginStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (LoginStatusEnum item
                : LoginStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String sanitizeText(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        String normalized = value
                .replace('\r', ' ')
                .replace('\n', ' ')
                .replace('\t', ' ')
                .trim();

        return normalized.length() <= maxLength
                ? normalized
                : normalized.substring(0, maxLength);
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

    /**
     * 登录日志数据范围。
     */
    private record LoginLogScope(
            Long schoolId,
            Long campusId) {
    }
}