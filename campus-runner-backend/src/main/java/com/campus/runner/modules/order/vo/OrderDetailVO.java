package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单详情 VO。
 *
 * App 和后台都可以复用。
 */
@Data
@Builder
public class OrderDetailVO {

    private Long orderId;

    private Long schoolId;

    private Long campusId;

    private String orderNo;

    private String requestId;

    private Long userId;

    private Long runnerId;

    private Long categoryId;

    private String categoryCode;

    private String categoryName;

    private Long pickupLocationId;

    private String pickupLocationName;

    private String pickupAddressDetail;

    /**
     * 取件码脱敏值。
     *
     * 不返回明文取件码。
     */
    private String pickupCodeMasked;

    private Long deliveryLocationId;

    private String deliveryLocationName;

    private String deliveryAddressDetail;

    private String contactName;

    private String contactPhone;

    private String itemDescription;

    private String orderRemark;

    private BigDecimal orderAmount;

    private BigDecimal commissionRateSnapshot;

    private BigDecimal platformCommissionAmount;

    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private LocalDateTime expectDeliveryTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private LocalDateTime payTime;

    private LocalDateTime acceptTime;

    private LocalDateTime pickupTime;

    private LocalDateTime deliveryStartTime;

    private LocalDateTime deliveredTime;

    private LocalDateTime completeTime;

    private LocalDateTime cancelTime;

    private String cancelReason;

    private String closeReason;

    /**
     * 状态日志。
     */
    private List<OrderStatusLogVO> statusLogs;
}