package com.campus.runner.modules.log.service;

/**
 * 登录日志服务。
 */
public interface LoginLogService {

    /**
     * 记录登录日志。
     *
     * @param loginUserType 登录用户类型：1 小程序用户，2 管理员
     * @param loginUserId 登录用户 ID，登录失败时可以为空
     * @param loginAccount 登录账号
     * @param loginIp 登录 IP
     * @param loginDevice 登录设备
     * @param userAgent User-Agent
     * @param loginStatus 登录状态：0 失败，1 成功
     * @param failReason 失败原因
     */
    void recordLoginLog(Integer loginUserType,
                        Long loginUserId,
                        String loginAccount,
                        String loginIp,
                        String loginDevice,
                        String userAgent,
                        Integer loginStatus,
                        String failReason);
}