package com.campus.runner.modules.ocr.mq;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * OCR 识别 MQ 消息体。
 *
 * 注意：
 * 1. MQ 里只放必要字段。
 * 2. 不要把文件内容、OCR结果、大文本塞进 MQ。
 * 3. 消费者拿 jobId 回查数据库，保证以数据库为准。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OcrRecognizeMessage {

    /**
     * OCR任务ID。
     */
    private Long jobId;

    /**
     * OCR任务编号。
     */
    private String jobNo;

    /**
     * 触发类型：
     * CREATE / APP_RETRY / ADMIN_REPROCESS。
     */
    private String triggerType;

    /**
     * 本次触发的 requestId。
     */
    private String requestId;

    /**
     * 操作人ID。
     *
     * 小程序用户触发时是 userId；
     * 管理员触发时是 adminId；
     * 系统触发时可以是 0。
     */
    private Long operatorId;
}