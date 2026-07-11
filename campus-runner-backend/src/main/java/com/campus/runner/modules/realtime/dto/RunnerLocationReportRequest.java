package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员位置上报请求。
 *
 * PUT /app-api/v1/runner/location
 */
@Data
public class RunnerLocationReportRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotNull(message = "订单ID不能为空")
    private Long orderId;

    /**
     * 客户端位置序号。
     */
    private Long clientSeq;

    @NotNull(message = "经度不能为空")
    @DecimalMin(value = "-180.0", message = "经度不能小于-180")
    @DecimalMax(value = "180.0", message = "经度不能大于180")
    private BigDecimal longitude;

    @NotNull(message = "纬度不能为空")
    @DecimalMin(value = "-90.0", message = "纬度不能小于-90")
    @DecimalMax(value = "90.0", message = "纬度不能大于90")
    private BigDecimal latitude;

    private BigDecimal accuracy;

    private BigDecimal speed;

    private BigDecimal direction;

    private BigDecimal altitude;

    /**
     * 客户端上报时间。
     *
     * 为空时后端用当前时间。
     */
    private LocalDateTime reportTime;

    /**
     * REST / WEBSOCKET
     */
    @Size(max = 32, message = "sourceType长度不能超过32位")
    private String sourceType;

    /**
     * 客户端原始 JSON。
     */
    @Size(max = 2000, message = "rawJson长度不能超过2000位")
    private String rawJson;
}