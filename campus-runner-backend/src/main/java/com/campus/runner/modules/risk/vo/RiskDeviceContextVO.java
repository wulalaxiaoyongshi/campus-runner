package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 设备上下文 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskDeviceContextVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String contextNo;

    private String requestId;

    private Long userId;

    private String deviceFingerprint;

    private String deviceModel;

    private String systemVersion;

    private String appVersion;

    private String platform;

    private String networkType;

    private String clientIp;

    private BigDecimal latitude;

    private BigDecimal longitude;

    private Integer emulatorFlag;

    private String emulatorFlagName;

    private Integer proxyFlag;

    private String proxyFlagName;

    private Integer rootFlag;

    private String rootFlagName;

    private Integer riskScore;

    private Integer riskLevel;

    private String riskLevelName;

    private String rawJson;

    private LocalDateTime reportTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}