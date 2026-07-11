package com.campus.runner.modules.dispatch.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.dispatch.dto.DispatchAutoStartDTO;
import com.campus.runner.modules.dispatch.dto.DispatchCandidateQueryDTO;
import com.campus.runner.modules.dispatch.dto.DispatchConfigUpdateDTO;
import com.campus.runner.modules.dispatch.dto.DispatchManualAssignDTO;
import com.campus.runner.modules.dispatch.dto.DispatchTaskPageQueryDTO;
import com.campus.runner.modules.dispatch.dto.DispatchTaskRetryDTO;
import com.campus.runner.modules.dispatch.service.AdminDispatchService;
import com.campus.runner.modules.dispatch.vo.DispatchCandidateListVO;
import com.campus.runner.modules.dispatch.vo.DispatchConfigVO;
import com.campus.runner.modules.dispatch.vo.DispatchOperationVO;
import com.campus.runner.modules.dispatch.vo.DispatchTaskDetailVO;
import com.campus.runner.modules.dispatch.vo.DispatchTaskVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台智能派单 Controller。
 *
 * 模块：P08 智能派单与订单推荐。
 *
 * 注意：
 * 当前项目 Controller 不使用 @SaCheckPermission 注解，
 * 所以这里在每个接口方法内部手动调用：
 *
 * StpKit.ADMIN.checkPermission(...)
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/dispatch")
public class AdminDispatchController {

    private final AdminDispatchService adminDispatchService;

    /**
     * 查询智能派单配置。
     *
     * GET /admin-api/v1/dispatch/config
     */
    @GetMapping("/config")
    public Result<DispatchConfigVO> getConfig() {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_CONFIG_QUERY
        );

        return Result.success(
                adminDispatchService.getConfig()
        );
    }

    /**
     * 修改智能派单配置。
     *
     * PUT /admin-api/v1/dispatch/config
     */
    @PutMapping("/config")
    public Result<DispatchConfigVO> updateConfig(
            @Valid @RequestBody DispatchConfigUpdateDTO updateDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_CONFIG_UPDATE
        );

        return Result.success(
                adminDispatchService.updateConfig(updateDTO)
        );
    }

    /**
     * 启动订单自动派单。
     *
     * POST /admin-api/v1/dispatch/orders/{orderId}/auto-dispatch
     */
    @PostMapping("/orders/{orderId}/auto-dispatch")
    public Result<DispatchOperationVO> startAutoDispatch(
            @PathVariable("orderId")
            @NotNull(message = "orderId不能为空")
            Long orderId,
            @Valid @RequestBody DispatchAutoStartDTO startDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_ORDER_AUTO
        );

        return Result.success(
                adminDispatchService.startAutoDispatch(
                        orderId,
                        startDTO
                )
        );
    }

    /**
     * 计算订单候选跑腿员。
     *
     * GET /admin-api/v1/dispatch/orders/{orderId}/candidates
     *
     * 示例：
     * /admin-api/v1/dispatch/orders/1/candidates?limit=10&refresh=false
     */
    @GetMapping("/orders/{orderId}/candidates")
    public Result<DispatchCandidateListVO> calculateCandidates(
            @PathVariable("orderId")
            @NotNull(message = "orderId不能为空")
            Long orderId,
            @Valid @ModelAttribute DispatchCandidateQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_CANDIDATE_QUERY
        );

        return Result.success(
                adminDispatchService.calculateCandidates(
                        orderId,
                        queryDTO
                )
        );
    }

    /**
     * 人工分派订单给跑腿员。
     *
     * POST /admin-api/v1/dispatch/orders/{orderId}/manual-assign
     */
    @PostMapping("/orders/{orderId}/manual-assign")
    public Result<DispatchOperationVO> manualAssign(
            @PathVariable("orderId")
            @NotNull(message = "orderId不能为空")
            Long orderId,
            @Valid @RequestBody DispatchManualAssignDTO assignDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_MANUAL_ASSIGN
        );

        return Result.success(
                adminDispatchService.manualAssign(
                        orderId,
                        assignDTO
                )
        );
    }

    /**
     * 分页查询派单任务。
     *
     * GET /admin-api/v1/dispatch/tasks
     *
     * 示例：
     * /admin-api/v1/dispatch/tasks?pageNo=1&pageSize=10
     */
    @GetMapping("/tasks")
    public Result<PageResult<DispatchTaskVO>> pageTasks(
            @Valid @ModelAttribute DispatchTaskPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_TASK_QUERY
        );

        return Result.success(
                adminDispatchService.pageTasks(queryDTO)
        );
    }

    /**
     * 查询派单任务详情。
     *
     * GET /admin-api/v1/dispatch/tasks/{taskId}
     */
    @GetMapping("/tasks/{taskId}")
    public Result<DispatchTaskDetailVO> getTaskDetail(
            @PathVariable("taskId")
            @NotNull(message = "taskId不能为空")
            Long taskId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_TASK_QUERY
        );

        return Result.success(
                adminDispatchService.getTaskDetail(taskId)
        );
    }

    /**
     * 重试失败派单任务。
     *
     * POST /admin-api/v1/dispatch/tasks/{taskId}/retry
     */
    @PostMapping("/tasks/{taskId}/retry")
    public Result<DispatchOperationVO> retryTask(
            @PathVariable("taskId")
            @NotNull(message = "taskId不能为空")
            Long taskId,
            @Valid @RequestBody DispatchTaskRetryDTO retryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.DISPATCH_TASK_RETRY
        );

        return Result.success(
                adminDispatchService.retryTask(
                        taskId,
                        retryDTO
                )
        );
    }
}