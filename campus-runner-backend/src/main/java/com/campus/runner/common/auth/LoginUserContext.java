package com.campus.runner.common.auth;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;

import java.util.Collections;
import java.util.List;

/**
 * 当前用户上下文。
 *
 * 为什么要用 ThreadLocal：
 * 1. Controller、Service、Mapper 之间不用层层传 userId。
 * 2. 当前请求内可以随时获取当前登录用户。
 *
 * 安全注意：
 * 1. ThreadLocal 只适合保存当前请求线程中的数据。
 * 2. 请求结束后必须 clear。
 * 3. 如果不 clear，Tomcat 线程复用时可能出现用户串号。
 */
public final class LoginUserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private LoginUserContext() {
    }

    /**
     * 设置当前登录用户。
     */
    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }


    /**
     * 获取当前登录用户。
     */
    public static LoginUser get() {
        return HOLDER.get();
    }
    /**
     * 判断当前线程是否存在登录用户。
     *
     * @return true 表示当前请求已有登录用户上下文
     */
    public static boolean hasLoginUser() {
        return HOLDER.get() != null;
    }

    /**
     * 获取当前登录用户类型。
     *
     * @return 当前用户类型，可能为 null
     */
    public static Integer getCurrentUserType() {
        LoginUser loginUser = HOLDER.get();
        return loginUser == null ? null : loginUser.getUserType();
    }

    /**
     * 获取当前管理员用户 ID。
     *
     * 业务含义：
     * 1. 先校验当前请求是否已经登录。
     * 2. 再校验当前登录用户是否是管理员。
     * 3. 如果是管理员，则返回管理员 ID。
     *
     * 使用场景：
     * 1. /admin-api/v1/**
     * 2. 管理端订单处理
     * 3. 跑腿员审核
     * 4. 提现审核
     * 5. 系统配置修改
     */
    public static Long getCurrentAdminUserId() {
        LoginUser loginUser = HOLDER.get();

        if (loginUser == null || loginUser.getUserId() == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED);
        }

        if (!LoginUserTypeEnum.ADMIN_USER.getCode().equals(loginUser.getUserType())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }

        return loginUser.getUserId();
    }
    /**
     * 获取当前小程序用户 ID。
     *
     * 业务含义：
     * 1. 先校验当前请求是否已经登录。
     * 2. 再校验当前登录用户是否是小程序用户。
     * 3. 如果是小程序用户，则返回用户 ID。
     *
     * 使用场景：
     * 1. /app-api/v1/users/me
     * 2. /app-api/v1/orders/**
     * 3. /app-api/v1/wallet/**
     * 4. /app-api/v1/runner/**
     *
     * 为什么不能直接用 getRequiredUserId：
     * getRequiredUserId 只能判断是否登录，不能判断用户类型。
     * 如果管理员 token 误访问小程序接口，getRequiredUserId 也会返回管理员 ID。
     */
    public static Long getCurrentAppUserId() {
        LoginUser loginUser = HOLDER.get();

        if (loginUser == null || loginUser.getUserId() == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED);
        }

        if (!LoginUserTypeEnum.APP_USER.getCode().equals(loginUser.getUserType())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN);
        }

        return loginUser.getUserId();
    }

    /**
     * 获取当前用户角色列表。
     *
     * @return 当前用户角色列表，没有上下文时返回空集合
     */
    public static List<String> getRoles() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null || loginUser.getRoles() == null) {
            return Collections.emptyList();
        }
        return loginUser.getRoles();
    }

    /**
     * 获取当前用户权限列表。
     *
     * @return 当前用户权限列表，没有上下文时返回空集合
     */
    public static List<String> getPermissions() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null || loginUser.getPermissions() == null) {
            return Collections.emptyList();
        }
        return loginUser.getPermissions();
    }

    /**
     * 判断当前是否是小程序用户。
     */
    public static boolean isAppUser() {
        LoginUser loginUser = HOLDER.get();
        return loginUser != null
                && LoginUserTypeEnum.APP_USER.getCode().equals(loginUser.getUserType());
    }

    /**
     * 判断当前是否是管理员。
     */
    public static boolean isAdminUser() {
        LoginUser loginUser = HOLDER.get();
        return loginUser != null
                && LoginUserTypeEnum.ADMIN_USER.getCode().equals(loginUser.getUserType());
    }
    /**
     * 判断当前用户是否拥有某个权限。
     *
     * @param permissionCode 权限编码
     * @return true 表示拥有该权限
     */
    public static boolean hasPermission(String permissionCode) {
        List<String> permissions = getPermissions();
        return permissions.contains(PermissionCodeConstant.ALL) || permissions.contains(permissionCode);
    }

    /**
     * 清理当前线程用户信息。
     *
     * 这个方法必须在请求结束后执行。
     */
    public static void clear() {
        HOLDER.remove();
    }
}