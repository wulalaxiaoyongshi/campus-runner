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
public class AdminComplaintDetailVO {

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

    private Long handleUser;

    private LocalDateTime handleTime;

    private String handleResult;

    private BigDecimal refundAmount;

    private BigDecimal penaltyAmount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /*
     * 订单当前状态快照。
     */
    private Integer orderStatus;

    private String orderStatusText;

    private Integer payStatus;

    private String payStatusText;

    private Integer fundStatus;

    private String fundStatusText;

    private BigDecimal orderAmount;

    private BigDecimal runnerIncomeAmount;

    private BigDecimal platformCommissionAmount;

    private List<ComplaintEvidenceVO> evidences;
}