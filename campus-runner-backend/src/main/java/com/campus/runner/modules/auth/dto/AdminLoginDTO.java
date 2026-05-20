package com.campus.runner.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员登录请求 DTO。
 */
@Data
public class AdminLoginDTO {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 64, message = "用户名长度必须在3到64位之间")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度必须在6到64位之间")
    private String password;

    /** 验证码唯一标识，当前阶段预留。 */
    private String captchaKey;

    /** 用户输入的验证码，当前阶段预留。 */
    private String captchaCode;
}
