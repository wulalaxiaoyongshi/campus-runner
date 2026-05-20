package com.campus.runner.common.auth;

import cn.dev33.satoken.stp.StpInterface;
import com.campus.runner.modules.auth.service.AdminPermissionQueryService;
import com.campus.runner.modules.auth.service.AppPermissionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

/**
 * Sa-Token 权限数据提供者。
 *
 * 作用：
 * 1. 当你调用 @SaCheckPermission 时，Sa-Token 会来这里查询当前账号有哪些权限。
 * 2. loginType = app 表示小程序端。
 * 3. loginType = admin 表示管理后台端。
 *
 * 当前阶段说明：
 * 1. 第 7.1 步只先跑通权限框架。
 * 2. 第 7.4 步会改成从 admin_role、admin_permission 等表中查询。
 *
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {
    /**
     * 管理端权限查询服务。
     */
    private final AdminPermissionQueryService adminPermissionQueryService;

    /**
     * 小程序端权限查询服务。
     */
    private final AppPermissionQueryService appPermissionQueryService;
    /**
     * 返回当前账号拥有的权限码。
     *  @param loginId   当前登录用户 ID
     *  @param loginType 登录体系类型：admin 或 app
     *  @return 权限编码列表
     */
    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        Long id = toLong(loginId);
        if (id == null) {
            return Collections.emptyList();
        }

        if ("admin".equals(loginType)) {
            return adminPermissionQueryService.getPermissionCodes(id);
        }

        if ("app".equals(loginType)) {
            return appPermissionQueryService.getPermissionCodes(id);
        }

        return Collections.emptyList();
    }

    /**
     * 返回当前账号拥有的角色。
     */
    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        Long id = toLong(loginId);

        if (id == null) {
            return Collections.emptyList();
        }

        if ("admin".equals(loginType)) {
            return adminPermissionQueryService.getRoleCodes(id);
        }

        if ("app".equals(loginType)) {
            return appPermissionQueryService.getRoleCodes(id);
        }

        return Collections.emptyList();
    }
    /**
     * 把 Sa-Token 传入的 loginId 转成 Long。
     *
     * @param loginId 登录 ID
     * @return Long 类型 ID
     */
    private Long toLong(Object loginId) {
        if (loginId == null) {
            return null;
        }
        return Long.valueOf(loginId.toString());
    }
}