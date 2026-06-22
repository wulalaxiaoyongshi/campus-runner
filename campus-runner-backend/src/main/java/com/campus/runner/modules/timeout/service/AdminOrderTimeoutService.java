package com.campus.runner.modules.timeout.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.timeout.dto.OrderTimeoutRuleUpdateRequest;
import com.campus.runner.modules.timeout.dto.OrderTimeoutTaskPageQueryDTO;
import com.campus.runner.modules.timeout.dto.TimeoutCompensationScanRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskCancelRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskRetryRequest;
import com.campus.runner.modules.timeout.vo.OrderTimeoutOperationResultVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutRuleVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskDetailVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskPageVO;
import com.campus.runner.modules.timeout.vo.TimeoutCompensationScanResultVO;

import java.util.List;

/**
 * 后台订单超时管理服务。
 *
 * 覆盖 P02 后台 7 个接口：
 * 1. 查询订单超时规则
 * 2. 修改订单超时规则
 * 3. 分页查询订单超时任务
 * 4. 查询订单超时任务详情
 * 5. 执行超时任务补偿扫描
 * 6. 重试失败超时任务
 * 7. 取消待执行超时任务
 */
public interface AdminOrderTimeoutService {

    /**
     * 查询订单超时规则列表。
     */
    List<OrderTimeoutRuleVO> listRules();

    /**
     * 修改订单超时规则。
     */
    OrderTimeoutRuleVO updateRule(
            String ruleCode,
            OrderTimeoutRuleUpdateRequest request
    );

    /**
     * 分页查询订单超时任务。
     */
    PageResult<OrderTimeoutTaskPageVO> pageTasks(
            OrderTimeoutTaskPageQueryDTO queryDTO
    );

    /**
     * 查询订单超时任务详情。
     */
    OrderTimeoutTaskDetailVO getTaskDetail(
            Long taskId
    );

    /**
     * 执行超时任务补偿扫描。
     */
    TimeoutCompensationScanResultVO compensationScan(
            TimeoutCompensationScanRequest request
    );

    /**
     * 重试失败超时任务。
     */
    OrderTimeoutOperationResultVO retryTask(
            Long taskId,
            TimeoutTaskRetryRequest request
    );

    /**
     * 取消待执行超时任务。
     */
    OrderTimeoutOperationResultVO cancelTask(
            Long taskId,
            TimeoutTaskCancelRequest request
    );
}