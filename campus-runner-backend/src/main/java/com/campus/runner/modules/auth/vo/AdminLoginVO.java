package com.campus.runner.modules.auth.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 管理端登录返回 VO。
 */
@Data
@Builder
public class AdminLoginVO {

    /**
     * 管理端 token。
     */
    private String token;

    /**
     * 管理员 ID。
     */
    private Long adminId;

    /**
     * 管理员账号。
     */
    private String username;

    /**
     * 管理员真实姓名。
     */
    private String realName;

    /**
     * 管理员角色列表。
     */
    private List<String> roles;

    /**
     * 管理员权限列表。
     */
    private List<String> permissions;
}