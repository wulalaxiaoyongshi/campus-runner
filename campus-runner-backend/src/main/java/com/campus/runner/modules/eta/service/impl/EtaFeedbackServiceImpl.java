package com.campus.runner.modules.eta.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.entity.EtaPrediction;
import com.campus.runner.modules.eta.mapper.EtaPredictionMapper;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.order.entity.CampusOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * ETA 反馈闭环服务实现。
 *
 * 核心作用：
 * 订单真实送达后，把实际送达时间写回 eta_prediction。
 *
 * 例如：
 * 1. 系统之前预测 18:30 送达。
 * 2. 跑腿员实际 18:38 标记送达。
 * 3. absolute_error_minutes = 8.00。
 *
 * 这些数据后续会被 ETA 回测任务用于计算：
 * MAE、RMSE、P50、P90、10分钟内准确率。
 */
@Service
@RequiredArgsConstructor
public class EtaFeedbackServiceImpl
        implements EtaFeedbackService {

    private static final Long NOT_DELETED = 0L;

    private final EtaPredictionMapper etaPredictionMapper;

    private final EtaCacheService etaCacheService;

    /**
     * 回填订单实际送达时间。
     */
    @Override
    public void fillActualDeliveryTime(
            CampusOrder order,
            LocalDateTime actualDeliveryAt,
            Long operatorId) {

        validateOrder(order);

        if (actualDeliveryAt == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "实际送达时间不能为空"
            );
        }

        List<EtaPrediction> predictions =
                listOrderPredictionsNeedFeedback(
                        order.getId()
                );

        if (predictions.isEmpty()) {
            /*
             * 没有 ETA 预测记录时，不抛异常。
             *
             * 原因：
             * ETA 是增强能力，不能因为没有预测记录，
             * 影响跑腿员标记送达这个主流程。
             */
            etaCacheService.evictLatestEta(
                    order.getId()
            );
            return;
        }

        for (EtaPrediction prediction : predictions) {
            fillOnePrediction(
                    prediction,
                    actualDeliveryAt,
                    operatorId
            );
        }

        /*
         * 订单已经送达，最新 ETA 缓存没有继续展示的意义。
         * 删除后，前端如果再查，会走数据库历史记录。
         */
        etaCacheService.evictLatestEta(
                order.getId()
        );
    }

    /**
     * 查询当前订单下还没有回填实际送达时间的 ETA 记录。
     */
    private List<EtaPrediction> listOrderPredictionsNeedFeedback(
            Long orderId) {

        LambdaQueryWrapper<EtaPrediction> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                EtaPrediction::getOrderId,
                orderId
        );

        wrapper.isNotNull(
                EtaPrediction::getPredictedDeliveryAt
        );

        wrapper.isNull(
                EtaPrediction::getActualDeliveryAt
        );

        wrapper.eq(
                EtaPrediction::getDeleted,
                NOT_DELETED
        );

        wrapper.orderByAsc(
                EtaPrediction::getId
        );

        return etaPredictionMapper.selectList(wrapper);
    }

    /**
     * 回填单条 ETA 预测记录。
     */
    private void fillOnePrediction(
            EtaPrediction prediction,
            LocalDateTime actualDeliveryAt,
            Long operatorId) {

        BigDecimal errorMinutes =
                calculateAbsoluteErrorMinutes(
                        prediction.getPredictedDeliveryAt(),
                        actualDeliveryAt
                );

        LambdaUpdateWrapper<EtaPrediction> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                EtaPrediction::getId,
                prediction.getId()
        );

        wrapper.eq(
                EtaPrediction::getDeleted,
                NOT_DELETED
        );

        /*
         * 幂等保护：
         * 已经回填过的记录不重复覆盖。
         */
        wrapper.isNull(
                EtaPrediction::getActualDeliveryAt
        );

        wrapper.set(
                EtaPrediction::getActualDeliveryAt,
                actualDeliveryAt
        );

        wrapper.set(
                EtaPrediction::getAbsoluteErrorMinutes,
                errorMinutes
        );

        wrapper.set(
                EtaPrediction::getUpdateUser,
                operatorId == null ? 0L : operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        etaPredictionMapper.update(
                null,
                wrapper
        );
    }

    /**
     * 计算绝对误差分钟数。
     */
    private BigDecimal calculateAbsoluteErrorMinutes(
            LocalDateTime predictedDeliveryAt,
            LocalDateTime actualDeliveryAt) {

        if (predictedDeliveryAt == null
                || actualDeliveryAt == null) {
            return BigDecimal.ZERO;
        }

        long millis =
                Math.abs(
                        Duration.between(
                                predictedDeliveryAt,
                                actualDeliveryAt
                        ).toMillis()
                );

        return BigDecimal.valueOf(millis)
                .divide(
                        BigDecimal.valueOf(60_000),
                        2,
                        RoundingMode.HALF_UP
                );
    }

    private void validateOrder(
            CampusOrder order) {

        if (order == null
                || order.getId() == null
                || order.getId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA反馈订单不能为空"
            );
        }
    }
}