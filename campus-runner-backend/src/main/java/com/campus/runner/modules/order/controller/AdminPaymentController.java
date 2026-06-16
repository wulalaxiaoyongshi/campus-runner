package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminPaymentPageQueryDTO;
import com.campus.runner.modules.order.service.AdminPaymentService;
import com.campus.runner.modules.order.vo.AdminPaymentPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端支付流水接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/payment-records")
public class AdminPaymentController {

    private final AdminPaymentService adminPaymentService;

    /**
     * 分页查询支付流水。
     *
     * GET /admin-api/v1/payment-records
     */
    @GetMapping
    public Result<PageResult<AdminPaymentPageVO>> pagePayments(
            @Valid AdminPaymentPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PAYMENT_LIST
        );

        return Result.success(
                adminPaymentService.pagePayments(queryDTO)
        );
    }
}