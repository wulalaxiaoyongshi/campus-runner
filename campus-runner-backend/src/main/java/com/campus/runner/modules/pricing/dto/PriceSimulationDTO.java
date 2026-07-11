package com.campus.runner.modules.pricing.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台模拟计算订单价格请求。
 *
 * POST /admin-api/v1/pricing/simulations
 *
 * 业务含义：
 * 管理员配置规则后，可以模拟一个订单场景，
 * 看看按当前规则会算出多少钱。
 *
 * 注意：
 * 模拟计算不写 price_quote 表。
 */
@Data
public class PriceSimulationDTO {

    /**
     * 幂等请求 ID。
     *
     * 模拟接口理论上不会产生业务数据，
     * 但为了防止重复点击造成大量计算，也可以做短时间幂等。
     */
    @Size(max = 64, message = "requestId 长度不能超过 64")
    private String requestId;

    /**
     * 分类 ID。
     */
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    /**
     * 取件地点 ID。
     *
     * 某些跑腿类型可以为空，例如仅送达任务。
     */
    private Long pickupLocationId;

    /**
     * 送达地点 ID。
     */
    @NotNull(message = "送达地点ID不能为空")
    private Long deliveryLocationId;

    /**
     * 重量，单位 kg。
     */
    @DecimalMin(value = "0.00", message = "重量不能小于 0")
    @Digits(integer = 8, fraction = 2, message = "重量格式不合法")
    private BigDecimal weightKg;

    /**
     * 期望送达时间。
     *
     * 夜间加价、高峰期加价会用到。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectDeliveryTime;
}