package com.campus.runner.modules.monitor.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 告警处理结果 VO。
 */
@Data
@Builder
public class BusinessAlertHandleResultVO {

    private Long alertId;

    private String alertNo;

    private Integer alertStatus;

    private String alertStatusText;

    private Integer version;

    private Integer handleType;

    private String handleTypeText;

    private LocalDateTime handleTime;

    private String message;
}