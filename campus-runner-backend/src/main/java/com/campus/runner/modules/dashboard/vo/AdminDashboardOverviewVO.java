package com.campus.runner.modules.dashboard.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 管理端工作台概览统计响应。
 *
 * 统计说明：
 * 1. 普通管理员只统计所属学校和校区；
 * 2. 超级管理员统计全平台；
 * 3. 金额字段使用 BigDecimal，禁止使用 double；
 * 4. 所有统计值均保证非 null。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminDashboardOverviewVO
        implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 今日创建的订单数量。
     *
     * 统计 campus_order.create_time。
     */
    private Long todayOrderCount;

    /**
     * 今日完成的订单数量。
     *
     * 统计 campus_order.complete_time，
     * 并要求订单当前状态为已完成。
     */
    private Long todayCompletedOrderCount;

    /**
     * 当前待跑腿员接单的订单数量。
     */
    private Long waitingAcceptOrderCount;

    /**
     * 当前处于处理中的投诉数量。
     *
     * 当前严格按照 complaint_status = 1 统计。
     */
    private Long processingComplaintCount;

    /**
     * 当前待审核的跑腿员申请数量。
     */
    private Long pendingRunnerApplicationCount;

    /**
     * 当前待审核的提现申请数量。
     */
    private Long pendingWithdrawCount;

    /**
     * 今日已经入账的平台收入。
     */
    private BigDecimal todayPlatformIncome;
}