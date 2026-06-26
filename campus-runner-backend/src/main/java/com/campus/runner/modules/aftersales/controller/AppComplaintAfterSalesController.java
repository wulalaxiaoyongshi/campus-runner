package com.campus.runner.modules.aftersales.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.aftersales.dto.AfterSalesCancelRequest;
import com.campus.runner.modules.aftersales.dto.ComplaintEvidenceAddRequest;
import com.campus.runner.modules.aftersales.dto.ComplaintPageQueryDTO;
import com.campus.runner.modules.aftersales.service.AppComplaintAfterSalesService;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;
import com.campus.runner.modules.aftersales.vo.ComplaintDetailVO;
import com.campus.runner.modules.aftersales.vo.ComplaintPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端投诉售后接口。
 *
 * P04 第四批：
 * 1. 我的投诉分页
 * 2. 投诉详情
 * 3. 补充投诉证据
 * 4. 撤回投诉
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/complaints")
public class AppComplaintAfterSalesController {

    private final AppComplaintAfterSalesService
            appComplaintAfterSalesService;

    /**
     * 分页查询我的投诉。
     *
     * GET /app-api/v1/complaints
     */
    @GetMapping
    public Result<PageResult<ComplaintPageVO>> pageMyComplaints(
            ComplaintPageQueryDTO queryDTO) {

        return Result.success(
                appComplaintAfterSalesService
                        .pageMyComplaints(queryDTO)
        );
    }

    /**
     * 查询投诉详情。
     *
     * GET /app-api/v1/complaints/{complaintId}
     */
    @GetMapping("/{complaintId}")
    public Result<ComplaintDetailVO> getMyComplaintDetail(
            @PathVariable Long complaintId) {

        return Result.success(
                appComplaintAfterSalesService
                        .getMyComplaintDetail(complaintId)
        );
    }

    /**
     * 补充投诉证据。
     *
     * POST /app-api/v1/complaints/{complaintId}/evidences
     */
    @PostMapping("/{complaintId}/evidences")
    public Result<AfterSalesOperationResultVO> addComplaintEvidences(
            @PathVariable Long complaintId,
            @Valid @RequestBody
            ComplaintEvidenceAddRequest request) {

        return Result.success(
                appComplaintAfterSalesService
                        .addComplaintEvidences(
                                complaintId,
                                request
                        )
        );
    }

    /**
     * 撤回投诉。
     *
     * POST /app-api/v1/complaints/{complaintId}/cancel
     */
    @PostMapping("/{complaintId}/cancel")
    public Result<AfterSalesOperationResultVO> cancelComplaint(
            @PathVariable Long complaintId,
            @Valid @RequestBody
            AfterSalesCancelRequest request) {

        return Result.success(
                appComplaintAfterSalesService
                        .cancelComplaint(
                                complaintId,
                                request
                        )
        );
    }
}