package com.campus.runner.infrastructure.wechat;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 开发环境微信登录 Mock 客户端。
 *
 * 作用：
 * 1. 本地没有微信 appid/secret 时，也能跑通登录流程。
 * 2. 固定返回同一个 openid，避免每次 wx.login code 变化都创建新用户。
 */
@Component
//只有当系统当前的运行环境被激活为 local（本地电脑）或 dev（开发环境）其中之一时，这个替身类才会生效；
@Profile({"local", "dev"})
public class MockWxLoginClient implements WxLoginClient {

    @Override
    public WxSessionDTO code2Session(String code) {
        // 1：它虽然接收了前端传来的 code，但它根本没用这个 code！
        // 2：它完全没有写任何发起 HTTP 网络请求的代码！
        // 3：它直接 new（这里用的是 builder 模式）了一个对象，写死了里面的值返回！
        return WxSessionDTO.builder()
                .openid("mock-openid-campus-runner")
                .unionid(null)
                .sessionKey("mock-session-key")
                .build();
    }
}