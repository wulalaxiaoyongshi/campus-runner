package com.campus.runner.modules.eta.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * App 下单前 ETA 估算请求。
 *
 * 对应接口：
 * POST /app-api/v1/eta/estimate
 *
 * 业务含义：
 * 用户正式创建订单前，根据分类、取件点、送达点、重量、计划时间，
 * 先估算一个预计配送时间。
 */
@Data
public class EtaEstimateDTO {

    /**
     * 客户端请求 ID。
     *
     * 作用：
     * 1. 防止用户重复点击“估算 ETA”。
     * 2. 配合 idempotent_record 做幂等。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64")
    private String requestId;

    /**
     * 订单分类 ID。
     */
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    /**
     * 取件地点 ID。
     *
     * ETA 必须知道从哪里到哪里，所以这里第一版要求必填。
     */
    @NotNull(message = "取件地点ID不能为空")
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    @NotNull(message = "送达地点ID不能为空")
    private Long deliveryLocationId;

    /**
     * 取件详细地址。
     *
     * 第一版主要用于快照保存。
     */
    @Size(max = 255, message = "取件详细地址长度不能超过255")
    private String pickupAddressDetail;

    /**
     * 送达详细地址。
     */
    @Size(max = 255, message = "送达详细地址长度不能超过255")
    private String deliveryAddressDetail;

    /**
     * 物品重量，单位 kg。
     *
     * 后续可用于重量修正 ETA。
     */
    @DecimalMin(value = "0.00", message = "重量不能小于0")
    @Digits(integer = 8, fraction = 2, message = "重量格式不合法")
    private BigDecimal weightKg;

    /**
     * 计划开始配送时间或期望送达时间。
     *
     * 第一版用于判断高峰期、夜间等时间因子。
     * 如果前端不传，后端默认使用当前时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectDeliveryTime;
}