package com.campus.runner.modules.auth.service.impl;

import cn.dev33.satoken.exception.NotLoginException;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.utils.IpUtils;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.auth.dto.AdminLoginDTO;
import com.campus.runner.modules.auth.security.AdminLoginSecurityService;
import com.campus.runner.modules.auth.service.AdminAuthService;
import com.campus.runner.modules.auth.service.AdminPermissionQueryService;
import com.campus.runner.modules.auth.vo.AdminCurrentUserVO;
import com.campus.runner.modules.auth.vo.AdminLoginVO;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端认证服务实现。
 *
 * 当前负责：
 * 1. 管理员登录。
 * 2. 查询当前管理员信息。
 * 3. 管理员退出登录。
 *
 * 使用技术：
 * 1. Sa-Token：管理端登录态管理。
 * 2. BCrypt：管理员密码校验。
 * 3. AdminLoginSecurityService：登录失败次数、账号/IP 锁定。
 * 4. AdminPermissionQueryService：查询角色和权限。
 * 5. AdminOperationLogService：记录管理员操作日志。
 */
@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    /**
     * 管理员 Mapper。
     */
    private final AdminUserMapper adminUserMapper;

    /**
     * 管理员操作日志服务。
     *
     * 注意：
     * 这个不是登录日志 LoginLogService。
     * 当前使用的是我们新写的 admin_operation_log 操作日志。
     */
    private final AdminOperationLogService adminOperationLogService;

    /**
     * 密码加密与校验工具。
     */
    private final PasswordEncoder passwordEncoder;

    /**
     * 登录安全服务。
     *
     * 用于登录前检查、失败次数记录、成功后清理失败记录。
     */
    private final AdminLoginSecurityService adminLoginSecurityService;

    /**
     * 管理员权限查询服务。
     */
    private final AdminPermissionQueryService adminPermissionQueryService;

    /**
     * 管理员登录。
     *
     * 流程：
     * 1. 获取用户名、IP、User-Agent。
     * 2. 登录安全检查。
     * 3. 查询管理员账号。
     * 4. 校验密码。
     * 5. 校验账号状态。
     * 6. Sa-Token 登录并生成 token。
     * 7. 更新最后登录时间和 IP。
     * 8. 记录管理员操作日志。
     * 9. 返回 token、角色、权限。
     */
    @Override
    public AdminLoginVO login(AdminLoginDTO loginDTO, HttpServletRequest request) {
        if (loginDTO == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "登录参数不能为空");
        }

        String username = normalizeUsername(loginDTO.getUsername());
        String clientIp = IpUtils.getClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        /*
         * 登录前安全检查：
         * 例如账号是否被临时锁定、IP 是否被限制。
         */
        adminLoginSecurityService.checkBeforeLogin(username, clientIp);

        AdminUser adminUser = adminUserMapper.selectByUsername(username);

        /*
         * 账号不存在。
         *
         * 企业级注意：
         * 这里不要提示“账号不存在”，统一提示“账号或密码错误”，避免被撞库。
         */
        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            adminLoginSecurityService.recordLoginFail(username, clientIp);

            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "账号或密码错误");
        }

        /*
         * BCrypt 密码校验。
         */
        boolean passwordMatched = passwordEncoder.matches(loginDTO.getPassword(), adminUser.getPassword());

        if (!passwordMatched) {
            adminLoginSecurityService.recordLoginFail(username, clientIp);

            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "账号或密码错误");
        }

        /*
         * 管理员账号被禁用。
         */
        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        /*
         * 登录成功：
         * 1. 清理失败次数。
         * 2. 执行 Sa-Token 登录。
         * 3. 获取 token。
         */
        adminLoginSecurityService.recordLoginSuccess(username, clientIp);

        StpKit.ADMIN.login(adminUser.getId());

        String token = StpKit.ADMIN.getTokenValue();

        /*
         * 更新管理员最近登录信息。
         */
        adminUserMapper.updateLastLoginInfo(adminUser.getId(), LocalDateTime.now(), clientIp);

        /*
         * 查询角色和权限。
         */
        List<String> roles = adminPermissionQueryService.getRoleCodes(adminUser.getId());
        List<String> permissions = adminPermissionQueryService.getPermissionCodes(adminUser.getId());

        /*
         * 记录管理员操作日志。
         *
         * 注意：
         * 这里使用的是新的 AdminOperationLogService.recordSuccess。
         * 不再调用 recordLoginLog。
         */
        adminOperationLogService.recordSuccess(
                adminUser,
                "认证中心",
                "管理员登录",
                adminUser.getId(),
                adminUser.getUsername(),
                buildLoginRequestParam(username, clientIp, userAgent),
                "登录成功"
        );

        return AdminLoginVO.builder()
                .token(token)
                .adminId(adminUser.getId())
                .username(adminUser.getUsername())
                .realName(adminUser.getRealName())
                .roles(roles)
                .permissions(permissions)
                .build();
    }

    /**
     * 查询当前管理员信息。
     */
    @Override
    public AdminCurrentUserVO getCurrentUser() {
        if (!StpKit.ADMIN.isLogin()) {
            throw NotLoginException.newInstance("admin", "-1", "未登录", null);
        }

        Long adminId = Long.valueOf(StpKit.ADMIN.getLoginId().toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        List<String> roles = adminPermissionQueryService.getRoleCodes(adminId);
        List<String> permissions = adminPermissionQueryService.getPermissionCodes(adminId);

        return AdminCurrentUserVO.builder()
                .adminId(adminUser.getId())
                .username(adminUser.getUsername())
                .realName(adminUser.getRealName())
                .roles(roles)
                .permissions(permissions)
                .build();
    }

    /**
     * 管理员退出登录。
     */
    @Override
    public void logout() {
        if (!StpKit.ADMIN.isLogin()) {
            return;
        }

        Long adminId = Long.valueOf(StpKit.ADMIN.getLoginId().toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);

        /*
         * 先记录日志，再退出。
         * 因为 logout 后再取 loginId 可能取不到。
         */
        if (adminUser != null && !isDeleted(adminUser.getDeleted())) {
            adminOperationLogService.recordSuccess(
                    adminUser,
                    "认证中心",
                    "管理员退出登录",
                    adminUser.getId(),
                    adminUser.getUsername(),
                    null,
                    "退出登录成功"
            );
        }

        StpKit.ADMIN.logout();
    }

    /**
     * 标准化用户名。
     */
    private String normalizeUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "用户名不能为空");
        }

        return username.trim();
    }

    /**
     * 构造登录日志参数。
     *
     * 注意：
     * 1. 不允许记录密码。
     * 2. 不允许记录 token。
     * 3. User-Agent 长度可能很长，这里简单截断。
     */
    private String buildLoginRequestParam(String username, String clientIp, String userAgent) {
        String safeUserAgent = userAgent;

        if (safeUserAgent != null && safeUserAgent.length() > 300) {
            safeUserAgent = safeUserAgent.substring(0, 300);
        }

        return "username=" + username
                + ", clientIp=" + clientIp
                + ", userAgent=" + safeUserAgent;
    }

    /**
     * 判断 deleted 是否表示已删除。
     *
     * 你的 deleted 字段设计：
     * 0 表示未删除；
     * 删除后写入主键 ID 或时间戳。
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}