package com.campus.runner.modules.ocr.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * OCR RocketMQ 配置。
 *
 * 配置前缀：
 * campus-runner.ocr.mq
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.ocr.mq")
public class OcrMqProperties {

    /**
     * 是否启用 OCR MQ。
     */
    private Boolean enabled = true;

    /**
     * OCR 识别 Topic。
     */
    private String topic = "campus_runner_ocr_recognize";

    /**
     * OCR 识别 Tag。
     */
    private String recognizeTag = "OCR_RECOGNIZE_START";

    /**
     * OCR 识别消费者组。
     */
    private String consumerGroup = "campus-runner-ocr-recognize-consumer-group";

    /**
     * Outbox 发布最大重试次数。
     */
    private Integer maxPublishRetryCount = 5;
}