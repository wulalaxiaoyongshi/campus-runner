package com.campus.runner.modules.ocr.service;

import com.campus.runner.modules.ocr.dto.AppOcrCreateJobDTO;
import com.campus.runner.modules.ocr.dto.AppOcrRetryDTO;
import com.campus.runner.modules.ocr.vo.OcrJobVO;

/**
 * 小程序 OCR 服务。
 */
public interface AppOcrService {

    /**
     * 创建 OCR 识别任务。
     *
     * 说明：
     * 1. 只创建任务和 Outbox 事件。
     * 2. 不在接口线程里直接调用 OCR.space。
     * 3. 实际识别由 RocketMQ 消费者异步完成。
     */
    OcrJobVO createJob(AppOcrCreateJobDTO dto);

    /**
     * 查询我的 OCR 任务详情。
     */
    OcrJobVO getMyJobDetail(Long jobId);

    /**
     * 重试失败 OCR 任务。
     */
    OcrJobVO retryFailedJob(Long jobId, AppOcrRetryDTO dto);
}