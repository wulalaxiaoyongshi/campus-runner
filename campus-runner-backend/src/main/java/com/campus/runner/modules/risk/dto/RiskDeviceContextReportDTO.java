package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 小程序上报设备上下文 DTO。
 */
@Data
public class RiskDeviceContextReportDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotBlank(message = "设备指纹不能为空")
    @Size(max = 128, message = "设备指纹长度不能超过128位")
    private String deviceFingerprint;

    @Size(max = 128, message = "设备型号长度不能超过128位")
    private String deviceModel;

    @Size(max = 64, message = "系统版本长度不能超过64位")
    private String systemVersion;

    @Size(max = 64, message = "应用版本长度不能超过64位")
    private String appVersion;

    @Size(max = 64, message = "平台长度不能超过64位")
    private String platform;

    @Size(max = 64, message = "网络类型长度不能超过64位")
    private String networkType;

    private BigDecimal latitude;

    private BigDecimal longitude;

    /**
     * 是否模拟器：0否，1是。
     */
    private Integer emulatorFlag;

    /**
     * 是否代理网络：0否，1是。
     */
    private Integer proxyFlag;

    /**
     * 是否越狱/root：0否，1是。
     */
    private Integer rootFlag;

    /**
     * 原始上报 JSON。
     */
    private String rawJson;
}