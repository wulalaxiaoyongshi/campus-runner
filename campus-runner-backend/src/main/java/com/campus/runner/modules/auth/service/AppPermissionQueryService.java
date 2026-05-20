package com.campus.runner.modules.auth.service;

import java.util.List;

/**
 * 小程序端权限查询服务。
 *
 * 业务作用：
 * 1. 根据 sys_user.user_status 判断是否拥有普通用户角色。
 * 2. 根据 sys_user.runner_status 判断是否拥有跑腿员角色。
 * 3. 给 Sa-Token 的 StpInterfaceImpl 提供 app 端权限数据。
 */
public interface AppPermissionQueryService {

    /**
     * 查询小程序用户角色编码列表。
     *
     * @param userId 小程序用户 ID，对应 sys_user.id
     * @return 角色编码列表
     */
    List<String> getRoleCodes(Long userId);

    /**
     * 查询小程序用户权限编码列表。
     *
     * @param userId 小程序用户 ID，对应 sys_user.id
     * @return 权限编码列表
     */
    List<String> getPermissionCodes(Long userId);
}