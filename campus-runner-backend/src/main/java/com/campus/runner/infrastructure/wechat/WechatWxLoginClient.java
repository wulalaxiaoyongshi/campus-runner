package com.campus.runner.infrastructure.wechat;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * 生产环境微信登录客户端。
 *
 * 注意：
 * 1. dev，local 环境使用 MockWxLoginClient。
 * 2. prod 环境使用该实现请求微信 code2Session。
 * 3. session_key 不返回给前端。
 */
@Component
@Profile({"local", "prod"})
@RequiredArgsConstructor
public class WechatWxLoginClient implements WxLoginClient {

    private static final String CODE2SESSION_URL =
            "https://api.weixin.qq.com/sns/jscode2session?appid={appid}&secret={secret}&js_code={code}&grant_type=authorization_code";

    private final WxMiniappProperties properties;
    private final ObjectMapper objectMapper;

    /**
     * 使用微信 code 换取 openid。
     *
     * @param code wx.login 返回的临时 code
     * @return 微信会话信息
     */
    @Override
    public WxSessionDTO code2Session(String code) {
        if (!StringUtils.hasText(properties.getAppId()) || !StringUtils.hasText(properties.getAppSecret())) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_LOGIN_FAILED, "微信小程序 appId 或 appSecret 未配置");
        }

        RestTemplate restTemplate = new RestTemplate();

        String responseBody = restTemplate.getForObject(
                CODE2SESSION_URL,
                String.class,
                properties.getAppId(),
                properties.getAppSecret(),
                code
        );
        //1断网防护拦截
        if (!StringUtils.hasText(responseBody)) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_LOGIN_FAILED, "微信登录接口无响应");
        }

        Map<String, Object> result;
        try {
            result = objectMapper.readValue(
                    responseBody,
                    new TypeReference<Map<String, Object>>() {
                    }
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_LOGIN_FAILED, "微信登录响应解析失败");
        }

        //2微信官方拒签防拦截
        Object errCode = result.get("errcode");
        if (errCode != null) {
            Object errMsg = result.get("errmsg");
            throw new BusinessException(ErrorCodeEnum.WECHAT_LOGIN_FAILED, "微信登录失败：" + errMsg);
        }

        String openid = (String) result.get("openid");
        String unionid = (String) result.get("unionid");
        String sessionKey = (String) result.get("session_key");
        //核心数据丢失防护拦截
        if (!StringUtils.hasText(openid)) {
            throw new BusinessException(ErrorCodeEnum.WECHAT_OPENID_EMPTY);
        }

        return WxSessionDTO.builder()
                .openid(openid)
                .unionid(unionid)
                .sessionKey(sessionKey)
                .build();
    }
}
