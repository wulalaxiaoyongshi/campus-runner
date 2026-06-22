package com.campus.runner.modules.monitor.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 内部业务告警创建结果。
 */
@Data
@Builder
public class BusinessAlertCreateResultVO {

    private Long alertId;

    private String alertNo;

    private String alertKey;

    private Integer alertStatus;

    private String alertStatusText;

    /**
     * 是否新建告警。
     */
    private Boolean created;

    /**
     * 是否合并到已有告警。
     */
    private Boolean merged;

    /**
     * 是否重新打开已解决告警。
     */
    private Boolean reopened;

    /**
     * 当前触发次数。
     */
    private Integer triggerCount;

    private LocalDateTime firstTriggerTime;

    private LocalDateTime lastTriggerTime;
}