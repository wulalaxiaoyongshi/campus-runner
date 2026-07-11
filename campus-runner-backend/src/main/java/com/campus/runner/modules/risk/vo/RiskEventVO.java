package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风险事件 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskEventVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String eventNo;

    private String eventType;

    private String eventTypeName;

    private String eventName;

    private Integer subjectType;

    private String subjectTypeName;

    private Long userId;

    private Long runnerId;

    private Long orderId;

    private String orderNo;

    private Long paymentId;

    private Long refundId;

    private Long complaintId;

    private String deviceFingerprint;

    private String clientIp;

    private Integer riskLevel;

    private String riskLevelName;

    private Integer riskScore;

    private Long ruleId;

    private String ruleCode;

    private String ruleName;

    private Integer eventStatus;

    private String eventStatusName;

    private Long caseId;

    private String eventContent;

    private String evidenceJson;

    private LocalDateTime occurTime;

    private LocalDateTime processTime;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}