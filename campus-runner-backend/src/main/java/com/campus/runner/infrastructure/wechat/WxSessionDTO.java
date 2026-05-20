package com.campus.runner.infrastructure.wechat;

import lombok.Builder;
import lombok.Data;

/**
 * 微信 code2Session 结果。
 */
@Data
@Builder
public class WxSessionDTO {

    /**
     * 小程序用户 openid。
     */
    private String openid;

    /**
     * 用户 unionid。
     */
    private String unionid;

    /**
     * 微信 session_key。
     *
     * 安全注意：
     * session_key 不允许返回给前端。
     */
    private String sessionKey;
}