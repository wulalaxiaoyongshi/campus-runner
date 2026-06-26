package com.campus.runner.modules.aftersales.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * P04 统一售后 MQ 配置。
 *
 * 当前只负责提供 Outbox 事件的 topic/tag。
 * 真正发布消息仍复用 P02 的 Outbox 发布器。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.after-sales.mq")
public class AfterSalesMqProperties {

    /**
     * 统一售后领域事件 Topic。
     */
    private String topic = "campus_runner_after_sales";

    /**
     * 售后案件创建事件。
     */
    private String caseCreatedTag =
            "AFTER_SALES_CASE_CREATED";

    /**
     * 补充证据事件。
     */
    private String evidenceAddedTag =
            "AFTER_SALES_EVIDENCE_ADDED";

    /**
     * 案件撤回/取消事件。
     */
    private String caseCancelledTag =
            "AFTER_SALES_CASE_CANCELLED";

    /**
     * 案件分派事件。
     */
    private String caseAssignedTag =
            "AFTER_SALES_CASE_ASSIGNED";

    /**
     * 添加备注事件。
     */
    private String noteAddedTag =
            "AFTER_SALES_NOTE_ADDED";

    /**
     * 案件关闭事件。
     */
    private String caseClosedTag =
            "AFTER_SALES_CASE_CLOSED";

    /**
     * Outbox 最大发布重试次数。
     */
    private Integer maxPublishRetryCount = 5;
}