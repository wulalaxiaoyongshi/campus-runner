package com.campus.runner.modules.aftersales.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * App 端退款记录 VO。
 */
@Data
@Builder
public class RefundRecordVO {

    private Long id;

    private String refundNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private BigDecimal refundAmount;

    private Integer refundStatus;

    private String refundStatusText;

    private String refundReason;

    private String failReason;

    private LocalDateTime applyTime;

    private LocalDateTime successTime;

    private LocalDateTime createTime;

    private Long afterSalesCaseId;

    private String afterSalesCaseNo;

    private Integer afterSalesCaseStatus;

    private String afterSalesCaseStatusText;

    private List<AfterSalesTimelineVO> timelines;
}