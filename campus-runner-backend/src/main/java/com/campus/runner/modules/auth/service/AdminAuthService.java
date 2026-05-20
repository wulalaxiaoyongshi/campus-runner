package com.campus.runner.modules.auth.service;

import com.campus.runner.modules.auth.dto.AdminLoginDTO;
import com.campus.runner.modules.auth.vo.AdminCurrentUserVO;
import com.campus.runner.modules.auth.vo.AdminLoginVO;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 管理端认证服务。
 */
public interface AdminAuthService {
    /**
     * 管理员登录。
     *
     * 业务含义：
     * 1. 校验账号密码。
     * 2. 校验管理员状态。
     * 3. 生成管理端 token。
     * 4. 返回管理员角色和权限。
     *
     * @param loginDTO 登录请求参数
     * @param request HTTP 请求对象，用于获取 IP、User-Agent
     * @return 登录结果
     */
    AdminLoginVO login(AdminLoginDTO loginDTO, HttpServletRequest request);
    /**
     * 获取当前登录管理员信息。
     *
     * 业务含义：
     * 1. 根据当前 token 获取 admin_user.id。
     * 2. 查询管理员基础信息。
     * 3. 查询管理员角色和权限。
     *
     * @return 当前管理员信息
     */
    AdminCurrentUserVO getCurrentUser();
    /**
     * 管理员退出登录。
     *
     * 业务含义：
     * 让当前管理端 token 失效。
     */
    void logout();
}
