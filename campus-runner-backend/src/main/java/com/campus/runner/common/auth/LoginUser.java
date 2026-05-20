package com.campus.runner.common.auth;

import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 当前登录用户对象。
 *
 * 注意：
 * 1. 这里只放当前请求需要的基础身份信息。
 * 2. 不要放密码、openid、sessionKey、学生证照片等敏感信息。
 * 3. 这个对象只表示当前请求身份，不等于数据库完整用户对象。
 */
@Data
@Builder
public class LoginUser implements Serializable {

    private Long userId;

    private Integer userType;

    private String username;

    private List<String> roles;

    private List<String> permissions;
}