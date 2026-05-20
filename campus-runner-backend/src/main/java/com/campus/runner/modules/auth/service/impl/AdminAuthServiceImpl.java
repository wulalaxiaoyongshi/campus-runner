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
import com.campus.runner.modules.log.service.LoginLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor // <--- 构造器注入（Constructor Injection）不用@Autowired了
public class AdminAuthServiceImpl implements AdminAuthService {

    private static final Integer LOGIN_USER_TYPE_ADMIN = 2;
    private static final Integer LOGIN_STATUS_FAIL = 0;
    private static final Integer LOGIN_STATUS_SUCCESS = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Integer SUPER_ADMIN_FLAG = 1;

    private final AdminUserMapper adminUserMapper;
    private final LoginLogService loginLogService;
    private final PasswordEncoder passwordEncoder;
    private final AdminLoginSecurityService adminLoginSecurityService;
    private final AdminPermissionQueryService adminPermissionQueryService;

    @Override
    public AdminLoginVO login(AdminLoginDTO loginDTO, HttpServletRequest request) {
        //不仅拿到了账号密码，
        // 还通过你之前写的 IpUtils 抓取了用户的真实 IP，
        // 以及用户使用的浏览器/设备信息（User-Agent）。
        String username = loginDTO.getUsername().trim();
        String clientIp = IpUtils.getClientIp(request);
        String userAgent = request.getHeader("User-Agent");

        adminLoginSecurityService.checkBeforeLogin(username, clientIp);

        AdminUser adminUser = adminUserMapper.selectByUsername(username);

        //查无此人 (if (adminUser == null))
        if (adminUser == null) {
            adminLoginSecurityService.recordLoginFail(username, clientIp);
            saveLoginLog(null, username, clientIp, userAgent, LOGIN_STATUS_FAIL, "账号或密码错误");
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "账号或密码错误");
        }
        //使用了 BCrypt 加密比对，有效防止数据库泄露后的彩虹表暴力破解。
        boolean passwordMatched = passwordEncoder.matches(loginDTO.getPassword(), adminUser.getPassword());
        if (!passwordMatched) {
            adminLoginSecurityService.recordLoginFail(username, clientIp);
            saveLoginLog(adminUser.getId(), username, clientIp, userAgent, LOGIN_STATUS_FAIL, "账号或密码错误");
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "账号或密码错误");
        }
        //账号被关小黑屋
        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {

            saveLoginLog(adminUser.getId(), username, clientIp, userAgent, LOGIN_STATUS_FAIL, "管理员账号已禁用");
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }


        adminLoginSecurityService.recordLoginSuccess(username, clientIp);

        StpKit.ADMIN.login(adminUser.getId());
        String token = StpKit.ADMIN.getTokenValue();
        //记录他最后一次活动时间，保存“登录成功”的日志。
        // 最后，用 @Builder 模式极其优雅地拼装了一个 AdminLoginVO（视图对象）返回给前端 Vue。
        adminUserMapper.updateLastLoginInfo(adminUser.getId(), LocalDateTime.now(),clientIp);
        saveLoginLog(adminUser.getId(), username, clientIp, userAgent, LOGIN_STATUS_SUCCESS, null);

        //安检全通过了！先去查出他拥有什么角色和权限。
        // 然后呼叫 Sa-Token 核心引擎，执行真正的登录动作，并生成一把独一无二的 token 钥匙。
        List<String> roles = adminPermissionQueryService.getRoleCodes(adminUser.getId());
        List<String> permissions = adminPermissionQueryService.getPermissionCodes(adminUser.getId());
        return AdminLoginVO.builder()
                .token(token)
                .adminId(adminUser.getId())
                .username(adminUser.getUsername())
                .realName(adminUser.getRealName())
                .roles(roles)
                .permissions(permissions)
                .build();
    }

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

    @Override
    public void logout() {
        if(StpKit.ADMIN.isLogin()) {
            StpKit.ADMIN.logout();
        }
    }


    /**
     * 保存管理员登录日志。
     *
     * 说明：
     * 1. 登录设备这里先写 PC_ADMIN。
     * 2. 以后如果你想记录浏览器、系统、设备类型，可以再解析 User-Agent。
     */
    private void saveLoginLog(Long adminId,
                              String username,
                              String clientIp,
                              String userAgent,
                              Integer loginStatus,
                              String failReason) {
        loginLogService.recordLoginLog(
                LOGIN_USER_TYPE_ADMIN,
                adminId,
                username,
                clientIp,
                "PC_ADMIN",
                userAgent,
                loginStatus,
                failReason
        );
    }
    /**
     * 判断 deleted 是否表示已删除。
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
