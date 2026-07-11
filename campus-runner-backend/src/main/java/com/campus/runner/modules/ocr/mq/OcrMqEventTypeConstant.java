package com.campus.runner.modules.ocr.mq;

/**
 * OCR MQ 事件常量。
 */
public final class OcrMqEventTypeConstant {

    private OcrMqEventTypeConstant() {
    }

    public static final String EVENT_TYPE_OCR_RECOGNIZE = "OCR_RECOGNIZE";

    public static final String AGGREGATE_TYPE_OCR_JOB = "OCR_JOB";

    public static final String TRIGGER_CREATE = "CREATE";

    public static final String TRIGGER_APP_RETRY = "APP_RETRY";

    public static final String TRIGGER_ADMIN_REPROCESS = "ADMIN_REPROCESS";

    public static String eventKey(Long jobId, String triggerType, String requestId) {
        return "OCR_RECOGNIZE:" + jobId + ":" + triggerType + ":" + requestId;
    }

    public static String mqKeys(Long jobId, String jobNo) {
        if (jobNo == null || jobNo.isBlank()) {
            return "OCR_JOB:" + jobId;
        }
        return "OCR_JOB:" + jobId + ":" + jobNo;
    }
}