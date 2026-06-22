package com.campus.runner.modules.monitor.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 管理端监控概览响应。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminMonitorOverviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 告警总数。
     */
    private Long totalAlertCount;

    /**
     * 当前未确认告警数量。
     */
    private Long newAlertCount;

    /**
     * 当前已确认告警数量。
     */
    private Long acknowledgedAlertCount;

    /**
     * 已解决告警数量。
     */
    private Long resolvedAlertCount;

    /**
     * 已忽略告警数量。
     */
    private Long ignoredAlertCount;

    /**
     * 未解决告警数量：未确认 + 已确认。
     */
    private Long unresolvedAlertCount;

    /**
     * 今日新增告警数量。
     */
    private Long todayNewAlertCount;

    /**
     * 严重告警数量。
     */
    private Long seriousAlertCount;

    /**
     * 紧急告警数量。
     */
    private Long urgentAlertCount;

    /**
     * 订单超时告警数量。
     */
    private Long orderTimeoutAlertCount;

    /**
     * 支付异常告警数量。
     */
    private Long paymentExceptionAlertCount;

    /**
     * 提现异常告警数量。
     */
    private Long withdrawExceptionAlertCount;

    /**
     * 投诉积压告警数量。
     */
    private Long complaintBacklogAlertCount;

    /**
     * 幂等异常告警数量。
     */
    private Long idempotentExceptionAlertCount;

    /**
     * 系统异常告警数量。
     */
    private Long systemExceptionAlertCount;

    /**
     * AI 异常告警数量。
     */
    private Long aiExceptionAlertCount;

    /**
     * 风控异常告警数量。
     */
    private Long riskExceptionAlertCount;
}