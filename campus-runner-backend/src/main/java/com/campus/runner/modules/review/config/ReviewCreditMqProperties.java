package com.campus.runner.modules.review.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * P03 评价与信用体系 MQ 配置。
 *
 * 事件写入 outbox_event，
 * 发布仍复用 P02 的 OutboxPublishScheduler。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.review-credit.mq")
public class ReviewCreditMqProperties {

    /**
     * P03 评价信用领域事件 Topic。
     */
    private String topic = "campus_runner_review_credit";

    /**
     * 评价创建事件 Tag。
     */
    private String reviewCreatedTag = "REVIEW_CREATED";

    /**
     * 评价申诉创建事件 Tag。
     */
    private String reviewAppealCreatedTag =
            "REVIEW_APPEAL_CREATED";

    /**
     * 评价可见性变更事件 Tag。
     */
    private String reviewVisibilityChangedTag =
            "REVIEW_VISIBILITY_CHANGED";

    /**
     * 评价申诉处理完成事件 Tag。
     */
    private String reviewAppealHandledTag =
            "REVIEW_APPEAL_HANDLED";

    /**
     * Outbox 最大发布重试次数。
     */
    private Integer maxPublishRetryCount = 5;
}