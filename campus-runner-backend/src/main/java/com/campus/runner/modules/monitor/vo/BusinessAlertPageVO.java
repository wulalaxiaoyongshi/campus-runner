package com.campus.runner.modules.monitor.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 业务告警分页响应 VO。
 */
@Data
@Builder
public class BusinessAlertPageVO {

    private Long alertId;

    private String alertNo;

    private String alertKey;

    private String alertTitle;

    private String alertContent;

    private Integer alertType;

    private String alertTypeText;

    private Integer alertLevel;

    private String alertLevelText;

    private Integer alertStatus;

    private String alertStatusText;

    private String bizType;

    private Long bizId;

    private String bizNo;

    private String sourceModule;

    private String triggerRule;

    private LocalDateTime firstTriggerTime;

    private LocalDateTime lastTriggerTime;

    private Integer triggerCount;

    private LocalDateTime acknowledgeTime;

    private LocalDateTime resolveTime;

    private LocalDateTime createTime;
}