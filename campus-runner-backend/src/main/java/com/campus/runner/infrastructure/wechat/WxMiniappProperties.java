package com.campus.runner.infrastructure.wechat;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.wechat.miniapp")
public class WxMiniappProperties {

    /**
     * 小程序 appId。
     */
    private String appId;

    /**
     * 小程序 appSecret。
     */
    private String appSecret;
}