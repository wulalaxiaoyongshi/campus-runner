package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AppComplaintVO {

    private Long complaintId;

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

    private Integer orderStatus;

    private String orderStatusText;

    private BigDecimal refundAmount;

    private LocalDateTime createTime;

    private List<ComplaintEvidenceVO> evidences;
}