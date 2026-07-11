package com.campus.runner.modules.ocr.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ocr.dto.AppOcrCreateJobDTO;
import com.campus.runner.modules.ocr.dto.AppOcrRetryDTO;
import com.campus.runner.modules.ocr.service.AppOcrService;
import com.campus.runner.modules.ocr.vo.OcrJobVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序 OCR 接口。
 *
 * 接口：
 * 1. POST /app-api/v1/ocr/jobs
 * 2. GET  /app-api/v1/ocr/jobs/{jobId}
 * 3. POST /app-api/v1/ocr/jobs/{jobId}/retry
 */
@Validated
@RestController
@RequestMapping("/app-api/v1/ocr/jobs")
@RequiredArgsConstructor
public class AppOcrController {

    private final AppOcrService appOcrService;

    /**
     * 创建 OCR 识别任务。
     */
    @PostMapping
    public Result<OcrJobVO> createJob(
            @Valid @RequestBody AppOcrCreateJobDTO dto) {

        StpKit.APP.checkLogin();

        return Result.success(appOcrService.createJob(dto));
    }

    /**
     * 查询我的 OCR 任务详情。
     */
    @GetMapping("/{jobId}")
    public Result<OcrJobVO> getMyJobDetail(
            @PathVariable
            @Positive(message = "OCR任务ID必须大于0")
            Long jobId) {

        StpKit.APP.checkLogin();

        return Result.success(
                appOcrService.getMyJobDetail(jobId)
        );
    }

    /**
     * 重试失败 OCR 任务。
     */
    @PostMapping("/{jobId}/retry")
    public Result<OcrJobVO> retryFailedJob(
            @PathVariable
            @Positive(message = "OCR任务ID必须大于0")
            Long jobId,
            @Valid @RequestBody AppOcrRetryDTO dto) {

        StpKit.APP.checkLogin();

        return Result.success(
                appOcrService.retryFailedJob(
                        jobId,
                        dto
                )
        );
    }
}