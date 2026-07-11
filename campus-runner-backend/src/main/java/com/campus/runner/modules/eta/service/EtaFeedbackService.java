package com.campus.runner.modules.eta.service;

import com.campus.runner.modules.order.entity.CampusOrder;

import java.time.LocalDateTime;

/**
 * ETA 反馈闭环服务。
 *
 * 作用：
 * 订单真实送达后，把实际送达时间回填到 eta_prediction，
 * 并计算预测误差 absolute_error_minutes。
 *
 * 为什么需要它：
 * 1. ETA 回测需要 actual_delivery_at。
 * 2. 模型指标 MAE / RMSE / P90 都依赖预测时间和实际时间。
 * 3. 没有这个闭环，回测任务就没有可统计样本。
 */
public interface EtaFeedbackService {

    /**
     * 回填订单实际送达时间。
     *
     * @param order 订单
     * @param actualDeliveryAt 实际送达时间
     * @param operatorId 操作人 ID
     */
    void fillActualDeliveryTime(
            CampusOrder order,
            LocalDateTime actualDeliveryAt,
            Long operatorId
    );
}