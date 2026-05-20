package com.campus.runner.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序微信登录请求 DTO。
 */
@Data
public class WxLoginDTO {

    /**
     * wx.login 返回的临时 code。
     */
    @NotBlank(message = "微信登录 code 不能为空")
    private String code;

    /**
     * 用户昵称。
     *
     * 第一版可由前端传入普通昵称。
     * 后续可以引导用户在个人资料页完善。
     */
    @Size(max = 64, message = "昵称长度不能超过64位")
    private String nickname;

    /**
     * 用户头像地址。
     */
    @Size(max = 512, message = "头像地址长度不能超过512位")
    private String avatarUrl;
}