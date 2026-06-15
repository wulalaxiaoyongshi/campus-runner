package com.campus.runner.modules.payment.entity;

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
 * 退款流水实体。
 *
 * 对应数据库表：refund_record。
 */
@Data
@TableName("refund_record")
public class RefundRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 平台退款流水号。
     */
    private String refundNo;

    /**
     * 商户退款单号。
     */
    private String outRefundNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 原支付记录 ID。
     */
    private Long paymentId;

    /**
     * 原支付流水号。
     */
    private String payNo;

    /**
     * 退款用户 ID。
     */
    private Long userId;

    /**
     * 退款渠道：1模拟退款，2微信退款。
     */
    private Integer refundChannel;

    /**
     * 退款金额。
     */
    private BigDecimal refundAmount;

    /**
     * 退款状态：0处理中，1退款成功，2退款失败。
     */
    private Integer refundStatus;

    /**
     * 退款原因。
     */
    private String refundReason;

    /**
     * 退款幂等请求 ID。
     */
    private String requestId;

    /**
     * 退款成功唯一键。
     */
    private String successKey;

    /**
     * 第三方退款单号。
     */
    private String transactionRefundId;

    /**
     * 退款回调处理状态。
     */
    private Integer notifyStatus;

    /**
     * 退款回调次数。
     */
    private Integer notifyCount;

    /**
     * 最近一次退款回调时间。
     */
    private LocalDateTime lastNotifyTime;

    /**
     * 退款成功时间。
     */
    private LocalDateTime refundTime;

    /**
     * 退款回调原始内容。
     */
    private String callbackContent;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}