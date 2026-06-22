package com.campus.runner.modules.timeout.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时规则 VO。
 */
@Data
@Builder
public class OrderTimeoutRuleVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String ruleCode;

    private String ruleName;

    private Integer triggerOrderStatus;

    private String triggerOrderStatusText;

    private Integer triggerPayStatus;

    private String triggerPayStatusText;

    private Integer triggerFundStatus;

    private String triggerFundStatusText;

    private Integer timeoutMinutes;

    private Integer timeoutAction;

    private String timeoutActionText;

    private Integer ruleStatus;

    private String ruleStatusText;

    private String mqTopic;

    private String mqTag;

    private Integer maxRetryCount;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}