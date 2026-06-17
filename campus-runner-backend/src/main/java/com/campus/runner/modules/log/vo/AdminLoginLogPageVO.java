package com.campus.runner.modules.log.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 管理端登录日志分页响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminLoginLogPageVO {

    private Long logId;

    private Long loginUserId;

    private Integer loginUserType;

    private String loginUserTypeText;

    /**
     * 小程序账号脱敏展示。
     *
     * 管理员用户名可以正常展示。
     */
    private String loginAccount;

    /**
     * 脱敏后的 IP。
     */
    private String loginIpMasked;

    /**
     * 经过长度限制的设备信息。
     */
    private String loginDevice;

    /**
     * 经过长度限制的 User-Agent 摘要。
     */
    private String userAgentSummary;

    private Integer loginStatus;

    private String loginStatusText;

    private String failReason;

    private String traceId;

    private LocalDateTime loginTime;
}