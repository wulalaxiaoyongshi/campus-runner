package com.campus.runner.modules.aftersales.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.CancelRequestPageQueryDTO;
import com.campus.runner.modules.aftersales.dto.RefundRecordPageQueryDTO;
import com.campus.runner.modules.aftersales.service.AppAfterSalesQueryService;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCasePageVO;
import com.campus.runner.modules.aftersales.vo.CancelRequestPageVO;
import com.campus.runner.modules.aftersales.vo.RefundRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端售后进度查询接口。
 *
 * P04 第五批：
 * 1. 取消申请查询
 * 2. 退款记录查询
 * 3. 统一售后案件查询
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppAfterSalesQueryController {

    private final AppAfterSalesQueryService
            appAfterSalesQueryService;

    /**
     * 分页查询我的订单取消申请。
     *
     * GET /app-api/v1/order-cancel-requests
     */
    @GetMapping("/order-cancel-requests")
    public Result<PageResult<CancelRequestPageVO>> pageMyCancelRequests(
            CancelRequestPageQueryDTO queryDTO) {

        return Result.success(
                appAfterSalesQueryService
                        .pageMyCancelRequests(queryDTO)
        );
    }

    /**
     * 查询我的订单取消申请详情。
     *
     * GET /app-api/v1/order-cancel-requests/{requestId}
     */
    @GetMapping("/order-cancel-requests/{requestId}")
    public Result<CancelRequestPageVO> getMyCancelRequestDetail(
            @PathVariable Long requestId) {

        return Result.success(
                appAfterSalesQueryService
                        .getMyCancelRequestDetail(requestId)
        );
    }

    /**
     * 分页查询我的退款记录。
     *
     * GET /app-api/v1/refunds
     */
    @GetMapping("/refunds")
    public Result<PageResult<RefundRecordVO>> pageMyRefunds(
            RefundRecordPageQueryDTO queryDTO) {

        return Result.success(
                appAfterSalesQueryService
                        .pageMyRefunds(queryDTO)
        );
    }

    /**
     * 查询我的退款详情。
     *
     * GET /app-api/v1/refunds/{refundId}
     */
    @GetMapping("/refunds/{refundId}")
    public Result<RefundRecordVO> getMyRefundDetail(
            @PathVariable Long refundId) {

        return Result.success(
                appAfterSalesQueryService
                        .getMyRefundDetail(refundId)
        );
    }

    /**
     * 分页查询我的统一售后案件。
     *
     * GET /app-api/v1/after-sales-cases
     */
    @GetMapping("/after-sales-cases")
    public Result<PageResult<AfterSalesCasePageVO>>
    pageMyAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO) {

        return Result.success(
                appAfterSalesQueryService
                        .pageMyAfterSalesCases(queryDTO)
        );
    }

    /**
     * 查询我的统一售后案件详情。
     *
     * GET /app-api/v1/after-sales-cases/{caseId}
     */
    @GetMapping("/after-sales-cases/{caseId}")
    public Result<AfterSalesCaseDetailVO>
    getMyAfterSalesCaseDetail(
            @PathVariable Long caseId) {

        return Result.success(
                appAfterSalesQueryService
                        .getMyAfterSalesCaseDetail(caseId)
        );
    }
}