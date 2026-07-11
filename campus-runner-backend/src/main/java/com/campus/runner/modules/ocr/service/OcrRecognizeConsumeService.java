package com.campus.runner.modules.ocr.service;

/**
 * OCR 识别 MQ 消费服务。
 */
public interface OcrRecognizeConsumeService {

    /**
     * 消费 OCR 识别消息。
     *
     * @param payloadJson MQ 消息体 JSON
     * @param messageId RocketMQ 消息ID
     * @param keys RocketMQ keys
     */
    void consume(String payloadJson, String messageId, String keys);
}