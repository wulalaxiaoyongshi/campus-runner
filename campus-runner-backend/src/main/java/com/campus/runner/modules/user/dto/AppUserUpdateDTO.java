package com.campus.runner.modules.user.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序用户修改个人信息请求 DTO。
 *
 * 安全边界：
 * 1. 小程序用户只能修改自己的基础资料。
 * 2. 小程序用户不能修改 openid、unionid、userStatus、runnerStatus。
 * 3. runnerStatus 只能由跑腿员申请和管理员审核流程修改。
 */
@Data
public class AppUserUpdateDTO {

    /**
     * 昵称。
     */
    @Size(max = 64, message = "昵称长度不能超过64位")
    private String nickname;

    /**
     * 头像 URL。
     */
    @Size(max = 512, message = "头像地址长度不能超过512位")
    private String avatarUrl;

    /**
     * 手机号。
     *
     * 允许为空。
     * 如果不为空，必须是中国大陆手机号格式。
     */
    @Pattern(regexp = "^$|^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 真实姓名。
     */
    @Size(max = 32, message = "真实姓名长度不能超过32位")
    private String realName;

    /**
     * 学号。
     */
    @Size(max = 64, message = "学号长度不能超过64位")
    private String studentNo;

    /**
     * 学院。
     */
    @Size(max = 128, message = "学院长度不能超过128位")
    private String college;

    /**
     * 性别：
     * 0 未知
     * 1 男
     * 2 女
     */
    private Integer gender;
}