package com.campus.runner.modules.order.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 校园跑腿订单主表实体。
 *
 * 对应数据库表：campus_order。
 */
@Data
@TableName("campus_order")
public class CampusOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 用户下单幂等请求 ID。
     */
    private String requestId;
    /**
     * 价格报价 ID。
     *
     * 用户创建订单时，如果传入 priceQuoteId，
     * 后端会校验该报价属于当前用户、未过期、未使用，
     * 然后把报价金额写入订单。
     */
    private Long priceQuoteId;

    /**
     * 定价规则版本快照。
     *
     * 作用：
     * 1. 订单创建后，即使后台改了定价规则，历史订单价格也不受影响。
     * 2. 后续排查价格争议时，可以知道当时使用的是哪版规则。
     */
    private String pricingVersion;
    /**
     * 下单用户 ID。
     */
    private Long userId;

    /**
     * 接单跑腿员用户 ID。
     */
    private Long runnerId;

    /**
     * 订单分类 ID。
     */
    private Long categoryId;

    /**
     * 订单分类编码快照。
     */
    private String categoryCode;

    /**
     * 订单分类名称快照。
     */
    private String categoryName;

    /**
     * 取件地点 ID。
     */
    private Long pickupLocationId;

    /**
     * 取件地点名称快照。
     */
    private String pickupLocationName;

    /**
     * 取件详细地址。
     */
    private String pickupAddressDetail;

    /**
     * 取件码密文或脱敏存储值。
     */
    private String pickupCodeCipher;

    /**
     * 送达地点 ID。
     */
    private Long deliveryLocationId;

    /**
     * 送达地点名称快照。
     */
    private String deliveryLocationName;

    /**
     * 送达详细地址。
     */
    private String deliveryAddressDetail;

    /**
     * 收件联系人姓名。
     */
    private String contactName;

    /**
     * 收件联系人手机号。
     */
    private String contactPhone;

    /**
     * 物品描述。
     */
    private String itemDescription;

    /**
     * 订单备注。
     */
    private String orderRemark;

    /**
     * 订单跑腿费金额。
     */
    private BigDecimal orderAmount;

    /**
     * 平台抽成比例快照。
     */
    private BigDecimal commissionRateSnapshot;

    /**
     * 平台抽成金额。
     */
    private BigDecimal platformCommissionAmount;

    /**
     * 跑腿员收入金额。
     */
    private BigDecimal runnerIncomeAmount;

    /**
     * 订单状态：
     * 0待支付，1待接单，2已接单，3已取件，4配送中，5待确认，
     * 6已完成，7已取消，8投诉处理中，9平台处理中，10已关闭。
     */
    private Integer orderStatus;

    /**
     * 支付状态：0未支付，1已支付，2已退款，3支付关闭。
     */
    private Integer payStatus;

    /**
     * 资金状态：0未冻结，1已冻结，2已结算，3已退款，4已关闭。
     */
    private Integer fundStatus;

    /**
     * 期望送达时间。
     */
    private LocalDateTime expectDeliveryTime;

    /**
     * 支付时间。
     */
    private LocalDateTime payTime;

    /**
     * 接单时间。
     */
    private LocalDateTime acceptTime;

    /**
     * 取件时间。
     */
    private LocalDateTime pickupTime;

    /**
     * 开始配送时间。
     */
    private LocalDateTime deliveryStartTime;

    /**
     * 送达时间。
     */
    private LocalDateTime deliveredTime;

    /**
     * 完成时间。
     */
    private LocalDateTime completeTime;

    /**
     * 取消时间。
     */
    private LocalDateTime cancelTime;

    /**
     * 取消原因。
     */
    private String cancelReason;

    /**
     * 关闭原因。
     */
    private String closeReason;

    /**
     * 乐观锁版本号。
     *
     * 本批代码先保留字段，后续 Service 中使用条件更新控制并发。
     */
    private Integer version;

    /**
     * 创建时间。
     */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /**
     * 创建人 ID。
     */
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    /**
     * 更新人 ID。
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    /**
     * 逻辑删除字段。
     */
    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}