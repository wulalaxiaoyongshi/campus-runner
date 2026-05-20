package com.campus.runner.modules.auth.service;

import com.campus.runner.modules.auth.dto.WxLoginDTO;
import com.campus.runner.modules.auth.vo.AppLoginVO;
import jakarta.servlet.http.HttpServletRequest;

/**
 * 小程序端认证服务。
 */
public interface AppAuthService {

    /**
     * 微信小程序登录。
     *
     * @param loginDTO 登录请求参数
     * @param request HTTP 请求对象，用于获取登录 IP
     * @return 登录结果
     */
    AppLoginVO wxLogin(WxLoginDTO loginDTO, HttpServletRequest request);

    /**
     * 小程序退出登录。
     */
    void logout();
}