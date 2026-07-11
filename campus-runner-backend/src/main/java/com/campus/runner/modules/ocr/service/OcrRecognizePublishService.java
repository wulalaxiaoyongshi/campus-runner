package com.campus.runner.modules.ocr.service;

import com.campus.runner.modules.ocr.entity.OcrJob;

/**
 * OCR 识别消息发布服务。
 *
 * 说明：
 * 1. 这里不直接发 RocketMQ。
 * 2. 这里创建 Outbox 事件。
 * 3. Outbox 扫描器负责真正发布 RocketMQ。
 */
public interface OcrRecognizePublishService {

    /**
     * 创建 OCR 识别 Outbox 事件。
     *
     * 注意：
     * 该方法必须在外层业务事务中调用。
     */
    void publishRecognizeJob(
            OcrJob job,
            String triggerType,
            String requestId,
            Long operatorId
    );
}