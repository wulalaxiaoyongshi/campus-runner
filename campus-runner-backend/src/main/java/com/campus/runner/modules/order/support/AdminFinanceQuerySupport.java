package com.campus.runner.modules.order.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.order.dto.AdminFinancePageQueryDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Objects;

/**
 * 管理端财务查询公共支持组件。
 *
 * 主要负责：
 * 1. 获取当前管理员；
 * 2. 校验管理员是否正常；
 * 3. 应用学校和校区数据权限；
 * 4. 规范化公共分页参数。
 */
@Component
@RequiredArgsConstructor
public class AdminFinanceQuerySupport {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private final AdminUserMapper adminUserMapper;

    /**
     * 获取当前已启用管理员。
     */
    public AdminUser getCurrentEnabledAdmin() {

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

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "管理员账号已被禁用"
            );
        }

        return adminUser;
    }

    /**
     * 规范化并校验分页公共参数。
     */
    public void normalizeAndValidate(
            AdminFinancePageQueryDTO queryDTO) {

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

        if (queryDTO.getSchoolId() != null
                && queryDTO.getSchoolId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "学校ID不合法"
            );
        }

        if (queryDTO.getCampusId() != null
                && queryDTO.getCampusId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "校区ID不合法"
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

    /**
     * 应用管理员数据权限。
     *
     * 普通管理员：
     * 只能查看自己所属学校和校区。
     *
     * 超级管理员：
     * 可以查询全部数据，也可以指定学校和校区。
     */
    public <T> void applyDataScope(
            LambdaQueryWrapper<T> wrapper,
            AdminUser adminUser,
            AdminFinancePageQueryDTO queryDTO,
            SFunction<T, ?> schoolColumn,
            SFunction<T, ?> campusColumn) {

        if (wrapper == null
                || adminUser == null
                || queryDTO == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员数据权限参数不完整"
            );
        }

        boolean superAdmin =
                SUPER_ADMIN_FLAG.equals(
                        adminUser.getSuperAdminFlag()
                );

        if (!superAdmin) {
            if (adminUser.getSchoolId() == null
                    || adminUser.getCampusId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "管理员所属学校或校区信息不完整"
                );
            }

            if (queryDTO.getSchoolId() != null
                    && !Objects.equals(
                    queryDTO.getSchoolId(),
                    adminUser.getSchoolId())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "无权限查询其他学校数据"
                );
            }

            if (queryDTO.getCampusId() != null
                    && !Objects.equals(
                    queryDTO.getCampusId(),
                    adminUser.getCampusId())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "无权限查询其他校区数据"
                );
            }

            wrapper.eq(
                    schoolColumn,
                    adminUser.getSchoolId()
            );

            wrapper.eq(
                    campusColumn,
                    adminUser.getCampusId()
            );

            return;
        }

        if (queryDTO.getSchoolId() != null) {
            wrapper.eq(
                    schoolColumn,
                    queryDTO.getSchoolId()
            );
        }

        if (queryDTO.getCampusId() != null) {
            wrapper.eq(
                    campusColumn,
                    queryDTO.getCampusId()
            );
        }
    }

    /**
     * 去除字符串前后空格，空字符串转 null。
     */
    public String trimToNull(String value) {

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