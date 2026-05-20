package com.campus.runner.infrastructure.wechat;

/**
 * 微信登录客户端接口。
 */
public interface WxLoginClient {

    /**
     * 使用 wx.login 返回的 code 换取 openid。
     *
     * @param code 微信临时 code
     * @return 微信会话信息
     */
    WxSessionDTO code2Session(String code);
}