package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminCloseOrderDTO;
import com.campus.runner.modules.order.dto.AdminForceCancelOrderDTO;
import com.campus.runner.modules.order.dto.AdminForceCompleteOrderDTO;
import com.campus.runner.modules.order.dto.AdminInterveneOrderDTO;
import com.campus.runner.modules.order.dto.AdminOrderPageQueryDTO;
import com.campus.runner.modules.order.service.AdminOrderService;
import com.campus.runner.modules.order.vo.AdminOrderOperationVO;
import com.campus.runner.modules.order.vo.AdminOrderPageVO;
import com.campus.runner.modules.order.vo.OrderAdminDetailVO;
import com.campus.runner.modules.order.vo.OrderStatusLogVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 后台订单管理接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/orders")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    /**
     * 后台分页查询订单。
     *
     * GET /admin-api/v1/orders
     */
    @GetMapping
    public Result<PageResult<AdminOrderPageVO>> pageOrders(@Valid AdminOrderPageQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_LIST);

        return Result.success(adminOrderService.pageOrders(queryDTO));
    }

    /**
     * 后台查询订单详情。
     *
     * GET /admin-api/v1/orders/{orderId}
     */
    @GetMapping("/{orderId}")
    public Result<OrderAdminDetailVO> getOrderDetail(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_DETAIL);

        return Result.success(adminOrderService.getOrderDetail(orderId));
    }

    /**
     * 后台查询订单状态日志。
     *
     * GET /admin-api/v1/orders/{orderId}/status-logs
     */
    @GetMapping("/{orderId}/status-logs")
    public Result<List<OrderStatusLogVO>> listStatusLogs(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_STATUS_LOG);

        return Result.success(adminOrderService.listStatusLogs(orderId));
    }

    /**
     * 管理员介入订单。
     *
     * POST /admin-api/v1/orders/{orderId}/intervene
     */
    @PostMapping("/{orderId}/intervene")
    public Result<AdminOrderOperationVO> interveneOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody AdminInterveneOrderDTO interveneDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_INTERVENE);

        return Result.success(adminOrderService.interveneOrder(orderId, interveneDTO));
    }

    /**
     * 管理员强制取消订单。
     *
     * POST /admin-api/v1/orders/{orderId}/force-cancel
     */
    @PostMapping("/{orderId}/force-cancel")
    public Result<AdminOrderOperationVO> forceCancelOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody AdminForceCancelOrderDTO cancelDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_FORCE_CANCEL);

        return Result.success(adminOrderService.forceCancelOrder(orderId, cancelDTO));
    }

    /**
     * 管理员强制完成订单。
     *
     * POST /admin-api/v1/orders/{orderId}/force-complete
     */
    @PostMapping("/{orderId}/force-complete")
    public Result<AdminOrderOperationVO> forceCompleteOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody AdminForceCompleteOrderDTO completeDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_FORCE_COMPLETE);

        return Result.success(adminOrderService.forceCompleteOrder(orderId, completeDTO));
    }

    /**
     * 管理员关闭订单。
     *
     * POST /admin-api/v1/orders/{orderId}/close
     */
    @PostMapping("/{orderId}/close")
    public Result<AdminOrderOperationVO> closeOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody AdminCloseOrderDTO closeDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.ORDER_CLOSE);

        return Result.success(adminOrderService.closeOrder(orderId, closeDTO));
    }
}