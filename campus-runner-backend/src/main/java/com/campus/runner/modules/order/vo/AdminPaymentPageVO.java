package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 管理端支付流水分页记录。
 *
 * 不返回 callbackContent、完整 OpenID 等敏感信息。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminPaymentPageVO {

    private Long paymentId;

    private Long schoolId;

    private Long campusId;

    private String payNo;

    private String outTradeNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Integer payChannel;

    private String payChannelText;

    private BigDecimal payAmount;

    private Integer payStatus;

    private String payStatusText;

    private String transactionId;

    private String requestId;

    private Integer notifyStatus;

    private Integer notifyCount;

    private LocalDateTime lastNotifyTime;

    private LocalDateTime payTime;

    private LocalDateTime expireTime;

    private LocalDateTime createTime;
}