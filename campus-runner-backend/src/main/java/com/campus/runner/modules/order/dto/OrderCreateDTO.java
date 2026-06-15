package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * App 创建订单请求体。
 *
 * 对应接口：
 * POST /app-api/v1/orders
 */
@Data
public class OrderCreateDTO {

    /**
     * 用户下单幂等请求 ID。
     *
     * 前端每次点击提交订单时生成 UUID。
     */
    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 长度不能超过 64 位")
    private String requestId;

    /**
     * 订单分类 ID。
     */
    @NotNull(message = "分类ID不能为空")
    private Long categoryId;

    /**
     * 取件地点 ID。
     *
     * 某些类型订单可以为空，例如自由描述任务。
     */
    private Long pickupLocationId;

    /**
     * 取件详细地址。
     */
    @Size(max = 255, message = "取件详细地址长度不能超过255位")
    private String pickupAddressDetail;

    /**
     * 取件码。
     *
     * 后端保存时会做脱敏/加密处理。
     */
    @Size(max = 255, message = "取件码长度不能超过255位")
    private String pickupCode;

    /**
     * 送达地点 ID。
     */
    @NotNull(message = "送达地点ID不能为空")
    private Long deliveryLocationId;

    /**
     * 送达详细地址。
     */
    @NotBlank(message = "送达详细地址不能为空")
    @Size(max = 255, message = "送达详细地址长度不能超过255位")
    private String deliveryAddressDetail;

    /**
     * 收件联系人姓名。
     */
    @NotBlank(message = "联系人姓名不能为空")
    @Size(max = 32, message = "联系人姓名长度不能超过32位")
    private String contactName;

    /**
     * 收件联系人手机号。
     */
    @NotBlank(message = "联系人手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系人手机号格式不正确")
    private String contactPhone;

    /**
     * 物品描述。
     */
    @Size(max = 255, message = "物品描述长度不能超过255位")
    private String itemDescription;

    /**
     * 订单备注。
     */
    @Size(max = 500, message = "订单备注长度不能超过500位")
    private String orderRemark;

    /**
     * 跑腿费金额。
     */
    @NotNull(message = "订单金额不能为空")
    @DecimalMin(value = "0.01", message = "订单金额必须大于0")
    private BigDecimal orderAmount;

    /**
     * 期望送达时间。
     */
    private LocalDateTime expectDeliveryTime;
}