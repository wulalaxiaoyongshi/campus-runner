package com.campus.runner.modules.order.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.admission.AcceptAdmission;
import com.campus.runner.modules.order.dto.RunnerCancelOrderDTO;
import com.campus.runner.modules.order.dto.RunnerOrderActionDTO;
import com.campus.runner.modules.order.dto.RunnerOrderPageQueryDTO;
import com.campus.runner.modules.order.dto.RunnerOrderProofDTO;
import com.campus.runner.modules.order.service.AppRunnerOrderService;
import com.campus.runner.modules.order.vo.RunnerCancelRequestVO;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import com.campus.runner.modules.order.vo.RunnerOrderPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/runner/orders")
public class AppRunnerOrderController {

    private final AppRunnerOrderService appRunnerOrderService;
    private final AcceptAdmission admission;

    /**
     * 查询我的接单。
     */
    @GetMapping
    public Result<PageResult<RunnerOrderPageVO>> pageMyRunnerOrders(
            @Valid RunnerOrderPageQueryDTO queryDTO) {

        return Result.success(
                appRunnerOrderService.pageMyRunnerOrders(queryDTO)
        );
    }

    /**
     * 接单。
     */
    @PostMapping("/{orderId}/accept")
    public Result<RunnerOrderActionVO> acceptOrder(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            RunnerOrderActionDTO actionDTO) {

        return admission.execute(orderId, () -> appRunnerOrderService.acceptOrder(orderId, actionDTO));
    }

    /**
     * 标记已取件。
     */
    @PostMapping("/{orderId}/pickup")
    public Result<RunnerOrderActionVO> pickupOrder(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            RunnerOrderProofDTO proofDTO) {

        return Result.success(
                appRunnerOrderService.pickupOrder(
                        orderId,
                        proofDTO
                )
        );
    }

    /**
     * 开始配送。
     */
    @PostMapping("/{orderId}/start-delivery")
    public Result<RunnerOrderActionVO> startDelivery(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            RunnerOrderActionDTO actionDTO) {

        return Result.success(
                appRunnerOrderService.startDelivery(
                        orderId,
                        actionDTO
                )
        );
    }

    /**
     * 标记已送达。
     */
    @PostMapping("/{orderId}/delivered")
    public Result<RunnerOrderActionVO> delivered(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            RunnerOrderProofDTO proofDTO) {

        return Result.success(
                appRunnerOrderService.delivered(
                        orderId,
                        proofDTO
                )
        );
    }

    /**
     * 跑腿员申请取消。
     */
    @PostMapping("/{orderId}/cancel-requests")
    public Result<RunnerCancelRequestVO> requestCancel(
            @PathVariable
            @Positive(message = "订单ID必须大于0")
            Long orderId,
            @Valid @RequestBody
            RunnerCancelOrderDTO cancelDTO) {

        return Result.success(
                appRunnerOrderService.requestCancel(
                        orderId,
                        cancelDTO
                )
        );
    }
}
