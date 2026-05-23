package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 新增管理员请求对象。
 *
 * 对应接口：
 * POST /admin-api/v1/admins
 *
 * 业务含义：
 * 1. 创建后台管理员账号。
 * 2. 可选地给管理员绑定角色。
 * 3. password 会在 Service 层使用 BCrypt 加密后入库。
 */
@Data
public class AdminCreateRequest {

    /**
     * 管理员用户名。
     *
     * 接口文档要求：
     * 1. 长度 3 到 64。
     * 2. 只能包含字母、数字、下划线。
     */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 3, max = 64, message = "用户名长度必须在 3 到 64 之间")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,64}$", message = "用户名只能包含字母、数字、下划线")
    private String username;

    /**
     * 登录密码。
     *
     * 接口文档要求：
     * 1. 长度 6 到 64。
     * 2. 入库前必须加密，不能保存明文。
     */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 64, message = "密码长度必须在 6 到 64 之间")
    private String password;

    /**
     * 管理员真实姓名。
     */
    @NotBlank(message = "真实姓名不能为空")
    @Size(min = 2, max = 32, message = "真实姓名长度必须在 2 到 32 之间")
    private String realName;

    /**
     * 手机号。
     *
     * 不是接口文档 required 字段，所以允许为空。
     */
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 邮箱。
     *
     * 不是接口文档 required 字段，所以允许为空。
     */
    @Email(message = "邮箱格式不正确")
    @Size(max = 128, message = "邮箱长度不能超过 128")
    private String email;

    /**
     * 角色 ID 列表。
     *
     * 说明：
     * 1. 接口文档中 roleIds 不是 required。
     * 2. 如果传了 roleIds，则至少要有 1 个角色。
     * 3. 每个 roleId 必须大于 0。
     */
    @Size(min = 1, message = "roleIds 至少选择一个角色")
    private List<@Positive(message = "角色ID必须大于0") Long> roleIds;
}