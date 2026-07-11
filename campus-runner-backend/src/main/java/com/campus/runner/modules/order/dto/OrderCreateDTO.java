package com.campus.runner.modules.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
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
    /**
     * 前端展示金额。
     *
     * P06 后端不再信任这个金额。
     * 真正订单金额以 price_quote.total_amount 为准。
     *
     * 保留这个字段只是为了兼容旧前端或前端展示。
     */
    private BigDecimal orderAmount;

    /**
     * 期望送达时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expectDeliveryTime;
    /**
     * 价格报价 ID。
     *
     * P06 智能定价接入后，创建订单必须使用后端生成的报价。
     *
     * 业务流程：
     * 1. 小程序先调用 POST /app-api/v1/pricing/quotes 创建报价。
     * 2. 后端返回 quoteId 和 totalAmount。
     * 3. 小程序创建订单时，把 quoteId 传给 createOrder。
     * 4. 后端根据 quoteId 查 price_quote，并使用 price_quote.total_amount 作为订单金额。
     *
     * 注意：
     * 前端传来的 orderAmount 不再作为可信金额。
     */
    @NotNull(message = "价格报价ID不能为空")
    private Long priceQuoteId;

    /**
     * 重量，单位 kg。
     *
     * 作用：
     * 创建订单时校验订单信息和报价信息是否一致。
     *
     * 例如：
     * 报价时按 1kg 算价，创建订单时不能偷偷变成 10kg。
     */
    @DecimalMin(value = "0.00", message = "重量不能小于0")
    @Digits(integer = 8, fraction = 2, message = "重量格式不合法")
    private BigDecimal weightKg;
}