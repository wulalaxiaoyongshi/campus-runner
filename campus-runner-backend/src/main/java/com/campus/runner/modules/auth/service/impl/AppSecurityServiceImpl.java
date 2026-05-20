package com.campus.runner.modules.auth.service.impl;

import com.campus.runner.common.auth.LoginUserContext;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.auth.service.AppSecurityService;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.RunnerStatusEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 小程序端业务安全校验服务实现。
 *
 * 业务作用：
 * 1. 校验当前小程序用户是否正常。
 * 2. 校验当前小程序用户是否为已认证跑腿员。
 *
 * 后续典型使用场景：
 * 1. 发布订单前，调用 checkCurrentUserEnabled。
 * 2. 接单前，调用 checkCurrentUserCertifiedRunner。
 * 3. 取件前，调用 checkCurrentUserCertifiedRunner。
 * 4. 送达前，调用 checkCurrentUserCertifiedRunner。
 * 5. 提现前，调用 checkCurrentUserCertifiedRunner。
 */
@Service
@RequiredArgsConstructor
public class AppSecurityServiceImpl implements AppSecurityService {

    private final SysUserMapper sysUserMapper;

    /**
     * 校验当前小程序用户是否正常。
     *
     * 业务规则：
     * 1. 当前请求必须是小程序用户。
     * 2. sys_user 必须存在。
     * 3. deleted 必须是 0。
     * 4. user_status 必须是 1。
     */
    @Override
    public void checkCurrentUserEnabled() {
        Long userId = LoginUserContext.getCurrentAppUserId();
        SysUser user = sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND);
        }

        if (!UserStatusEnum.ENABLED.getCode().equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED);
        }
    }

    /**
     * 校验当前小程序用户是否为已认证跑腿员。
     *
     * 业务规则：
     * 1. 当前请求必须是小程序用户。
     * 2. sys_user 必须存在。
     * 3. user_status 必须是 1。
     * 4. runner_status 必须是 2。
     */
    @Override
    public void checkCurrentUserCertifiedRunner() {
        Long userId = LoginUserContext.getCurrentAppUserId();
        SysUser user = sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND);
        }

        if (!UserStatusEnum.ENABLED.getCode().equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED);
        }

        if (!RunnerStatusEnum.CERTIFIED.getCode().equals(user.getRunnerStatus())) {
            throw new BusinessException(ErrorCodeEnum.RUNNER_NOT_CERTIFIED);
        }
    }

    /**
     * 判断逻辑删除字段是否表示已删除。
     *
     * @param deleted 逻辑删除字段值
     * @return true 表示已删除
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}