package com.campus.runner.modules.ocr.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ocr.dto.AdminOcrManualReviewDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrPageQueryDTO;
import com.campus.runner.modules.ocr.dto.AdminOcrReprocessDTO;
import com.campus.runner.modules.ocr.service.AdminOcrService;
import com.campus.runner.modules.ocr.vo.OcrJobVO;
import com.campus.runner.modules.ocr.vo.OcrStatisticsVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台 OCR 接口。
 *
 * 接口：
 * 1. GET  /admin-api/v1/ocr/jobs
 * 2. GET  /admin-api/v1/ocr/jobs/{jobId}
 * 3. POST /admin-api/v1/ocr/jobs/{jobId}/manual-review
 * 4. POST /admin-api/v1/ocr/jobs/{jobId}/reprocess
 * 5. GET  /admin-api/v1/ocr/statistics
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/ocr")
@RequiredArgsConstructor
public class AdminOcrController {

    private final AdminOcrService adminOcrService;

    /**
     * 分页查询 OCR 任务。
     */
    @GetMapping("/jobs")
    public Result<PageResult<OcrJobVO>> pageJobs(
            @Valid AdminOcrPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.OCR_QUERY);
        return Result.success(
                adminOcrService.pageJobs(queryDTO)
        );
    }

    /**
     * 查询 OCR 任务详情。
     */
    @GetMapping("/jobs/{jobId}")
    public Result<OcrJobVO> getJobDetail(
            @PathVariable
            @Positive(message = "OCR任务ID必须大于0")
            Long jobId) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.OCR_QUERY);
        return Result.success(
                adminOcrService.getJobDetail(jobId)
        );
    }

    /**
     * 人工复核 OCR 结果。
     */
    @PostMapping("/jobs/{jobId}/manual-review")
    public Result<OcrJobVO> manualReview(
            @PathVariable
            @Positive(message = "OCR任务ID必须大于0")
            Long jobId,
            @Valid @RequestBody AdminOcrManualReviewDTO dto) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.OCR_REVIEW);
        return Result.success(
                adminOcrService.manualReview(jobId, dto)
        );
    }

    /**
     * 后台重新执行 OCR 任务。
     */
    @PostMapping("/jobs/{jobId}/reprocess")
    public Result<OcrJobVO> reprocess(
            @PathVariable
            @Positive(message = "OCR任务ID必须大于0")
            Long jobId,
            @Valid @RequestBody AdminOcrReprocessDTO dto) {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.OCR_REPROCESS);
        return Result.success(
                adminOcrService.reprocess(jobId, dto)
        );
    }

    /**
     * OCR 统计指标。
     */
    @GetMapping("/statistics")
    public Result<OcrStatisticsVO> statistics() {

        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.OCR_STATISTICS);
        return Result.success(
                adminOcrService.statistics()
        );
    }
}