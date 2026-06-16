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
public class AdminComplaintPageVO {

    private Long complaintId;

    private Long schoolId;

    private Long campusId;

    private String complaintNo;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private Integer complaintType;

    private String complaintTypeText;

    private String complaintContent;

    private Integer complaintStatus;

    private String complaintStatusText;

    private BigDecimal refundAmount;

    private BigDecimal penaltyAmount;

    private Long handleUser;

    private LocalDateTime handleTime;

    private LocalDateTime createTime;
}