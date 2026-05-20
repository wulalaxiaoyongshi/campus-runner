package com.campus.runner.modules.auth.service;

/**
 * 小程序端业务安全校验服务。
 *
 * 业务作用：
 * 1. 校验当前小程序用户是否正常。
 * 2. 校验当前小程序用户是否是已认证跑腿员。
 *
 * 使用场景：
 * 1. 发布订单前，校验用户是否正常。
 * 2. 接单前，校验是否为已认证跑腿员。
 * 3. 取件、送达、提现前，校验是否为已认证跑腿员。
 */
public interface AppSecurityService {

    /**
     * 校验当前小程序用户是否正常。
     *
     * 如果用户不存在或被禁用，则抛出业务异常。
     */
    void checkCurrentUserEnabled();

    /**
     * 校验当前小程序用户是否为已认证跑腿员。
     *
     * 如果不是已认证跑腿员，则抛出业务异常。
     */
    void checkCurrentUserCertifiedRunner();
}