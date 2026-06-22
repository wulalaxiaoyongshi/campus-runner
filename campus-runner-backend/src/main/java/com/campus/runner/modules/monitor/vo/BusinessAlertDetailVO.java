package com.campus.runner.modules.monitor.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 业务告警详情 VO。
 */
@Data
@Builder
public class BusinessAlertDetailVO {

    private Long alertId;

    private Long schoolId;

    private Long campusId;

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

    private String sourceSystem;

    private String sourceModule;

    private String triggerRule;

    private LocalDateTime firstTriggerTime;

    private LocalDateTime lastTriggerTime;

    private Integer triggerCount;

    private Long acknowledgeUser;

    private LocalDateTime acknowledgeTime;

    private Long resolveUser;

    private LocalDateTime resolveTime;

    private String resolveRemark;

    private String extraJson;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    /**
     * 处理记录。
     */
    private List<AlertHandleRecordVO> handleRecords;
}