package com.campus.runner.modules.auth.service.impl;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.RoleCodeConstant;
import com.campus.runner.modules.auth.service.AppPermissionQueryService;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.RunnerStatusEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 小程序端权限查询服务实现。
 *
 * 设计说明：
 * 1. 小程序端第一版不做复杂 RBAC。
 * 2. 普通用户权限由 user_status 决定。
 * 3. 跑腿员权限由 runner_status 决定。
 * 4. runner_status = 2 表示已认证跑腿员。
 *
 * 为什么小程序端暂时不建 user_role 表：
 * 1. 小程序端角色简单，当前只有普通用户和跑腿员。
 * 2. 角色由业务状态决定，比 RBAC 更直观。
 * 3. 后期如果做骑手等级、校园代理、社团管理员，可以再扩展 app_user_role。
 */
@Service
@RequiredArgsConstructor
public class AppPermissionQueryServiceImpl implements AppPermissionQueryService {

    private final SysUserMapper sysUserMapper;

    /**
     * 查询小程序用户角色编码列表。
     *
     * @param userId 小程序用户 ID
     * @return 角色编码列表
     */
    @Override
    public List<String> getRoleCodes(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);

        List<String> roles = new ArrayList<>();

        /*
         * 用户不存在、被删除、被禁用时，不返回任何角色。
         */
        if (!isEnabledUser(user)) {
            return roles;
        }

        /*
         * 正常小程序用户拥有 APP_USER 角色。
         */
        roles.add(RoleCodeConstant.APP_USER);

        /*
         * 已认证跑腿员额外拥有 RUNNER 角色。
         */
        if (RunnerStatusEnum.CERTIFIED.getCode().equals(user.getRunnerStatus())) {
            roles.add(RoleCodeConstant.RUNNER);
        }

        return roles;
    }

    /**
     * 查询小程序用户权限编码列表。
     *
     * @param userId 小程序用户 ID
     * @return 权限编码列表
     */
    @Override
    public List<String> getPermissionCodes(Long userId) {
        SysUser user = sysUserMapper.selectById(userId);

        List<String> permissions = new ArrayList<>();

        /*
         * 用户不存在、被删除、被禁用时，不返回任何权限。
         */
        if (!isEnabledUser(user)) {
            return permissions;
        }

        /*
         * 普通小程序用户基础权限。
         */
        permissions.add(PermissionCodeConstant.App.USER_BASE);
        permissions.add(PermissionCodeConstant.App.ORDER_CREATE);
        permissions.add(PermissionCodeConstant.App.ORDER_VIEW);
        permissions.add(PermissionCodeConstant.App.WALLET_VIEW);

        /*
         * 已认证跑腿员权限。
         */
        if (RunnerStatusEnum.CERTIFIED.getCode().equals(user.getRunnerStatus())) {
            permissions.add(PermissionCodeConstant.App.RUNNER_ORDER_ACCEPT);
            permissions.add(PermissionCodeConstant.App.RUNNER_ORDER_OPERATE);
            permissions.add(PermissionCodeConstant.App.RUNNER_WITHDRAW);
        }

        return permissions;
    }

    /**
     * 判断用户是否正常可用。
     *
     * @param user 用户实体
     * @return true 表示用户正常
     */
    private boolean isEnabledUser(SysUser user) {
        if (user == null) {
            return false;
        }

        if (isDeleted(user.getDeleted())) {
            return false;
        }

        return UserStatusEnum.ENABLED.getCode().equals(user.getUserStatus());
    }

    /**
     * 判断逻辑删除字段是否表示已删除。
     *
     * 你的 deleted 字段设计：
     * 0 表示未删除；
     * 删除后写入主键 ID 或时间戳。
     *
     * @param deleted 逻辑删除字段值
     * @return true 表示已删除
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}