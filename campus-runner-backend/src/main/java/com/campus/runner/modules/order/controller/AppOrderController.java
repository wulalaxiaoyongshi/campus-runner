package com.campus.runner.modules.order.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AppOrderPageQueryDTO;
import com.campus.runner.modules.order.dto.MockPayOrderDTO;
import com.campus.runner.modules.order.dto.OrderCreateDTO;
import com.campus.runner.modules.order.dto.UserCancelOrderDTO;
import com.campus.runner.modules.order.dto.UserConfirmOrderDTO;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.vo.CancelOrderVO;
import com.campus.runner.modules.order.vo.ConfirmOrderVO;
import com.campus.runner.modules.order.vo.MockPayVO;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.order.vo.OrderDetailVO;
import com.campus.runner.modules.order.vo.OrderPageVO;
import com.campus.runner.modules.order.vo.OrderStatusLogVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 小程序端订单接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/orders")
public class AppOrderController {

    private final AppOrderService appOrderService;

    /**
     * 查询我的订单分页。
     *
     * GET /app-api/v1/orders
     */
    @GetMapping
    public Result<PageResult<OrderPageVO>> pageMyOrders(@Valid AppOrderPageQueryDTO queryDTO) {
        return Result.success(appOrderService.pageMyOrders(queryDTO));
    }

    /**
     * 创建订单。
     *
     * POST /app-api/v1/orders
     */
    @PostMapping
    public Result<OrderCreateVO> createOrder(@Valid @RequestBody OrderCreateDTO createDTO) {
        return Result.success(appOrderService.createOrder(createDTO));
    }

    /**
     * 查询订单详情。
     *
     * GET /app-api/v1/orders/{orderId}
     */
    @GetMapping("/{orderId}")
    public Result<OrderDetailVO> getOrderDetail(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId) {
        return Result.success(appOrderService.getOrderDetail(orderId));
    }

    /**
     * 模拟支付订单。
     *
     * POST /app-api/v1/orders/{orderId}/mock-pay
     */
    @PostMapping("/{orderId}/mock-pay")
    public Result<MockPayVO> mockPay(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody MockPayOrderDTO payDTO) {
        return Result.success(appOrderService.mockPay(orderId, payDTO));
    }

    /**
     * 用户取消订单。
     *
     * POST /app-api/v1/orders/{orderId}/cancel
     */
    @PostMapping("/{orderId}/cancel")
    public Result<CancelOrderVO> cancelOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody UserCancelOrderDTO cancelDTO) {
        return Result.success(appOrderService.cancelOrder(orderId, cancelDTO));
    }

    /**
     * 用户确认完成订单。
     *
     * POST /app-api/v1/orders/{orderId}/confirm
     */
    @PostMapping("/{orderId}/confirm")
    public Result<ConfirmOrderVO> confirmOrder(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId,
            @Valid @RequestBody UserConfirmOrderDTO confirmDTO) {
        return Result.success(appOrderService.confirmOrder(orderId, confirmDTO));
    }

    /**
     * 查询订单状态日志。
     *
     * GET /app-api/v1/orders/{orderId}/status-logs
     */
    @GetMapping("/{orderId}/status-logs")
    public Result<List<OrderStatusLogVO>> listStatusLogs(
            @PathVariable @Positive(message = "订单ID必须大于0") Long orderId) {
        return Result.success(appOrderService.listStatusLogs(orderId));
    }
}