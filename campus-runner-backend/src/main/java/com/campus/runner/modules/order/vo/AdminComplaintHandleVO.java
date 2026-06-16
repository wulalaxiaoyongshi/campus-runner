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
public class AdminComplaintHandleVO {

    private Long complaintId;

    private String complaintNo;

    private Long orderId;

    private String orderNo;

    private Integer complaintStatus;

    private String complaintStatusText;

    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private Boolean refunded;

    private Long refundId;

    private String refundNo;

    private BigDecimal refundAmount;

    private Long walletFlowId;

    private Long platformIncomeId;

    private Long handleUser;

    private LocalDateTime handleTime;

    private String handleResult;

    private String handleAction;
}