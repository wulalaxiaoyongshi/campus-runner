package com.campus.runner.modules.timeout.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.timeout.dto.OrderTimeoutRuleUpdateRequest;
import com.campus.runner.modules.timeout.dto.OrderTimeoutTaskPageQueryDTO;
import com.campus.runner.modules.timeout.dto.TimeoutCompensationScanRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskCancelRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskRetryRequest;
import com.campus.runner.modules.timeout.service.AdminOrderTimeoutService;
import com.campus.runner.modules.timeout.vo.OrderTimeoutOperationResultVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutRuleVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskDetailVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskPageVO;
import com.campus.runner.modules.timeout.vo.TimeoutCompensationScanResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 后台订单超时管理接口。
 *
 * P02 接口：
 * 1. 查询订单超时规则
 * 2. 修改订单超时规则
 * 3. 分页查询订单超时任务
 * 4. 查询订单超时任务详情
 * 5. 补偿扫描
 * 6. 重试任务
 * 7. 取消任务
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1")
public class AdminOrderTimeoutController {

    private final AdminOrderTimeoutService adminOrderTimeoutService;

    /**
     * 查询订单超时规则。
     *
     * GET /admin-api/v1/order-timeout-rules
     */
    @GetMapping("/order-timeout-rules")
    public Result<List<OrderTimeoutRuleVO>> listRules() {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_RULE_QUERY
        );

        return Result.success(
                adminOrderTimeoutService.listRules()
        );
    }

    /**
     * 修改订单超时规则。
     *
     * PUT /admin-api/v1/order-timeout-rules/{ruleCode}
     */
    @PutMapping("/order-timeout-rules/{ruleCode}")
    public Result<OrderTimeoutRuleVO> updateRule(
            @PathVariable String ruleCode,
            @Valid @RequestBody
            OrderTimeoutRuleUpdateRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_RULE_UPDATE
        );

        return Result.success(
                adminOrderTimeoutService
                        .updateRule(
                                ruleCode,
                                request
                        )
        );
    }

    /**
     * 分页查询订单超时任务。
     *
     * GET /admin-api/v1/order-timeout-tasks
     */
    @GetMapping("/order-timeout-tasks")
    public Result<PageResult<OrderTimeoutTaskPageVO>> pageTasks(
            OrderTimeoutTaskPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_TASK_QUERY
        );

        return Result.success(
                adminOrderTimeoutService.pageTasks(
                        queryDTO
                )
        );
    }

    /**
     * 查询订单超时任务详情。
     *
     * GET /admin-api/v1/order-timeout-tasks/{taskId}
     */
    @GetMapping("/order-timeout-tasks/{taskId}")
    public Result<OrderTimeoutTaskDetailVO> getTaskDetail(
            @PathVariable Long taskId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_TASK_QUERY
        );

        return Result.success(
                adminOrderTimeoutService
                        .getTaskDetail(taskId)
        );
    }

    /**
     * 执行订单超时任务补偿扫描。
     *
     * POST /admin-api/v1/order-timeout-tasks/compensation-scan
     */
    @PostMapping("/order-timeout-tasks/compensation-scan")
    public Result<TimeoutCompensationScanResultVO> compensationScan(
            @Valid @RequestBody
            TimeoutCompensationScanRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_TASK_SCAN
        );

        return Result.success(
                adminOrderTimeoutService
                        .compensationScan(request)
        );
    }

    /**
     * 重试订单超时任务。
     *
     * POST /admin-api/v1/order-timeout-tasks/{taskId}/retry
     */
    @PostMapping("/order-timeout-tasks/{taskId}/retry")
    public Result<OrderTimeoutOperationResultVO> retryTask(
            @PathVariable Long taskId,
            @Valid @RequestBody
            TimeoutTaskRetryRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_TASK_RETRY
        );

        return Result.success(
                adminOrderTimeoutService
                        .retryTask(
                                taskId,
                                request
                        )
        );
    }

    /**
     * 取消订单超时任务。
     *
     * POST /admin-api/v1/order-timeout-tasks/{taskId}/cancel
     */
    @PostMapping("/order-timeout-tasks/{taskId}/cancel")
    public Result<OrderTimeoutOperationResultVO> cancelTask(
            @PathVariable Long taskId,
            @Valid @RequestBody
            TimeoutTaskCancelRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .ORDER_TIMEOUT_TASK_CANCEL
        );

        return Result.success(
                adminOrderTimeoutService
                        .cancelTask(
                                taskId,
                                request
                        )
        );
    }
}