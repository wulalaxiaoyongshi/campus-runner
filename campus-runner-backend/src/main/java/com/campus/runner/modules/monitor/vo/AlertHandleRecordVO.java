package com.campus.runner.modules.monitor.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 告警处理记录 VO。
 */
@Data
@Builder
public class AlertHandleRecordVO {

    private Long id;

    private Long alertId;

    private String alertNo;

    private Integer handleType;

    private String handleTypeText;

    private Integer beforeStatus;

    private String beforeStatusText;

    private Integer afterStatus;

    private String afterStatusText;

    private Long handleUser;

    private String handleUsername;

    private String handleRemark;

    private String requestId;

    private String requestIp;

    private String traceId;

    private LocalDateTime handleTime;
}