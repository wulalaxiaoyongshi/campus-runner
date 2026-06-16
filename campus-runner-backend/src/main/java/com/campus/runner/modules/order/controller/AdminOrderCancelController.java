package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminCancelRequestHandleDTO;
import com.campus.runner.modules.order.dto.AdminCancelRequestPageQueryDTO;
import com.campus.runner.modules.order.service.AdminOrderCancelService;
import com.campus.runner.modules.order.vo.AdminCancelRequestHandleVO;
import com.campus.runner.modules.order.vo.AdminCancelRequestPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台订单取消申请接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/order-cancel-requests")
public class AdminOrderCancelController {

    private final AdminOrderCancelService adminOrderCancelService;

    /**
     * 分页查询订单取消申请。
     *
     * GET /admin-api/v1/order-cancel-requests
     */
    @GetMapping
    public Result<PageResult<AdminCancelRequestPageVO>>
    pageCancelRequests(
            @Valid AdminCancelRequestPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_CANCEL_REQUEST_LIST
        );

        return Result.success(
                adminOrderCancelService.pageCancelRequests(
                        queryDTO
                )
        );
    }

    /**
     * 管理员处理订单取消申请。
     *
     * POST
     * /admin-api/v1/order-cancel-requests/{cancelRequestId}/handle
     */
    @PostMapping("/{cancelRequestId}/handle")
    public Result<AdminCancelRequestHandleVO>
    handleCancelRequest(
            @PathVariable
            @Positive(message = "取消申请ID必须大于0")
            Long cancelRequestId,
            @Valid @RequestBody
            AdminCancelRequestHandleDTO handleDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_CANCEL_REQUEST_HANDLE
        );

        return Result.success(
                adminOrderCancelService.handleCancelRequest(
                        cancelRequestId,
                        handleDTO
                )
        );
    }
}