package com.campus.runner.modules.auth.service;

import java.util.List;

/**
 * 管理端权限查询服务。
 *
 * 业务作用：
 * 1. 查询管理员拥有的角色编码。
 * 2. 查询管理员拥有的权限编码。
 * 3. 清理管理员权限缓存。
 *
 * 使用场景：
 * 1. StpInterfaceImpl.getRoleList。
 * 2. StpInterfaceImpl.getPermissionList。
 * 3. 管理员角色或权限变更后清理缓存。
 */
public interface AdminPermissionQueryService {

    /**
     * 查询管理员角色编码列表。
     *
     * @param adminUserId 管理员用户 ID，对应 admin_user.id
     * @return 角色编码列表
     */
    List<String> getRoleCodes(Long adminUserId);

    /**
     * 查询管理员权限编码列表。
     *
     * @param adminUserId 管理员用户 ID，对应 admin_user.id
     * @return 权限编码列表
     */
    List<String> getPermissionCodes(Long adminUserId);

    /**
     * 清理管理员权限缓存。
     *
     * 业务含义：
     * 1. 管理员绑定角色后，需要清理缓存。
     * 2. 角色绑定权限后，需要清理相关管理员缓存。
     * 3. 角色或权限被禁用后，也需要清理缓存。
     *
     * @param adminUserId 管理员用户 ID
     */
    void clearPermissionCache(Long adminUserId);
}