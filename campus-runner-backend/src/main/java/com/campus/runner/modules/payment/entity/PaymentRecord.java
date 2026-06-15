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
 * 支付流水实体。
 *
 * 对应数据库表：payment_record。
 */
@Data
@TableName("payment_record")
public class PaymentRecord implements Serializable {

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
     * 平台支付流水号。
     */
    private String payNo;

    /**
     * 商户订单号。
     */
    private String outTradeNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 支付用户 ID。
     */
    private Long userId;

    /**
     * 支付渠道：1模拟支付，2微信支付。
     */
    private Integer payChannel;

    /**
     * 微信支付商户号，模拟支付可为空。
     */
    private String merchantId;

    /**
     * 小程序 appid，模拟支付可为空。
     */
    private String appid;

    /**
     * 支付用户 openid 脱敏值。
     */
    private String payerOpenidMasked;

    /**
     * 支付金额。
     */
    private BigDecimal payAmount;

    /**
     * 支付状态：0待支付，1支付成功，2支付失败，3支付关闭。
     */
    private Integer payStatus;

    /**
     * 第三方支付交易号。
     */
    private String transactionId;

    /**
     * 支付幂等请求 ID。
     */
    private String requestId;

    /**
     * 支付成功唯一键。
     */
    private String successKey;

    /**
     * 回调处理状态。
     */
    private Integer notifyStatus;

    /**
     * 支付回调次数。
     */
    private Integer notifyCount;

    /**
     * 最近一次支付回调时间。
     */
    private LocalDateTime lastNotifyTime;

    /**
     * 支付请求客户端 IP。
     */
    private String clientIp;

    /**
     * 支付成功时间。
     */
    private LocalDateTime payTime;

    /**
     * 支付过期时间。
     */
    private LocalDateTime expireTime;

    /**
     * 支付回调原始内容。
     *
     * MySQL json 字段这里先用 String 承接。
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