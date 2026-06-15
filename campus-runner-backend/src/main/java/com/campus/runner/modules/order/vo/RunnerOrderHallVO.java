package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RunnerOrderHallVO {

    private Long orderId;
    private String orderNo;

    private Long userId;

    private Long categoryId;
    private String categoryCode;
    private String categoryName;

    private Long pickupLocationId;
    private String pickupLocationName;

    private Long deliveryLocationId;
    private String deliveryLocationName;

    /**
     * 大厅不返回详细门牌地址、联系人和手机号。
     */
    private BigDecimal orderAmount;
    private BigDecimal runnerIncomeAmount;

    private Integer orderStatus;
    private String orderStatusText;

    private LocalDateTime expectDeliveryTime;
    private LocalDateTime createTime;
    private LocalDateTime payTime;
}