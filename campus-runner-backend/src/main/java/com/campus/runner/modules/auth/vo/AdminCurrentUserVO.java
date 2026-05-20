package com.campus.runner.modules.auth.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 当前登录管理员 VO。
 */
@Data
@Builder
public class AdminCurrentUserVO {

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