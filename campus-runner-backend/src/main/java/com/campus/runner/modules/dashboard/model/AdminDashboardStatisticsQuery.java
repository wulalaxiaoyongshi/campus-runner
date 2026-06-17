package com.campus.runner.modules.dashboard.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 工作台统计内部查询参数。
 *
 * 该对象只在 Dashboard 模块内部使用，
 * 不作为 Controller 请求 DTO 暴露给前端。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardStatisticsQuery {

    /**
     * 数据范围学校 ID。
     *
     * 超级管理员查询全平台时为空。
     */
    private Long schoolId;

    /**
     * 数据范围校区 ID。
     *
     * 超级管理员查询全平台时为空。
     */
    private Long campusId;

    /**
     * 今日开始时间，包含该时间。
     */
    private LocalDateTime todayStart;

    /**
     * 明日开始时间，不包含该时间。
     */
    private LocalDateTime tomorrowStart;

    /**
     * 待接单订单状态。
     */
    private Integer waitingAcceptOrderStatus;

    /**
     * 已完成订单状态。
     */
    private Integer completedOrderStatus;

    /**
     * 投诉处理中状态。
     */
    private Integer processingComplaintStatus;

    /**
     * 跑腿员申请待审核状态。
     */
    private Integer pendingRunnerApplicationStatus;

    /**
     * 提现待审核状态。
     */
    private Integer pendingWithdrawStatus;

    /**
     * 平台收入已入账状态。
     */
    private Integer recordedPlatformIncomeStatus;
}