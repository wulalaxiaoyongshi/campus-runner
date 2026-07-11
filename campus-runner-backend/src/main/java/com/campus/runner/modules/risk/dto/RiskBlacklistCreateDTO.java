package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台新增风险名单 DTO。
 */
@Data
public class RiskBlacklistCreateDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 主体类型：1用户，2跑腿员，3设备，4手机号。
     */
    @NotNull(message = "主体类型不能为空")
    private Integer subjectType;

    /**
     * 用户/跑腿员时可填。
     */
    private Long subjectId;

    /**
     * 主体值：
     * 用户ID、跑腿员ID、设备指纹、手机号。
     */
    @NotBlank(message = "主体值不能为空")
    @Size(max = 128, message = "主体值长度不能超过128位")
    private String subjectValue;

    private Long userId;

    private Long runnerId;

    @Size(max = 128, message = "设备指纹长度不能超过128位")
    private String deviceFingerprint;

    @Size(max = 32, message = "手机号长度不能超过32位")
    private String phone;

    /**
     * 名单等级：1提醒，2限制，3封禁。
     */
    @NotNull(message = "名单等级不能为空")
    private Integer blacklistLevel;

    @Size(max = 64, message = "原因类型长度不能超过64位")
    private String reasonType;

    @NotBlank(message = "原因说明不能为空")
    @Size(max = 500, message = "原因说明长度不能超过500位")
    private String reasonText;

    /**
     * 过期时间。
     * null 表示长期有效。
     */
    private LocalDateTime expireTime;
}