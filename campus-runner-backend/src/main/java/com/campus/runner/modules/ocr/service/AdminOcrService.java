package com.campus.runner.modules.ocr.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ocr.dto.AdminOcrManualReviewDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrPageQueryDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrReprocessDTO;
import com.campus.runner.modules.ocr.vo.OcrJobVO;
import com.campus.runner.modules.ocr.vo.OcrStatisticsVO;

/**
 * 后台 OCR 服务。
 */
public interface AdminOcrService {

    /**
     * 后台分页查询 OCR 任务。
     */
    PageResult<OcrJobVO> pageJobs(AdminOcrPageQueryDTO queryDTO);

    /**
     * 后台查询 OCR 任务详情。
     */
    OcrJobVO getJobDetail(Long jobId);

    /**
     * 后台人工复核 OCR 结果。
     */
    OcrJobVO manualReview(Long jobId, AdminOcrManualReviewDTO dto);

    /**
     * 后台重新执行 OCR 任务。
     */
    OcrJobVO reprocess(Long jobId, AdminOcrReprocessDTO dto);

    /**
     * 后台查询 OCR 统计指标。
     */
    OcrStatisticsVO statistics();
}