package com.campus.runner.modules.eta.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.enums.EtaEnabledStatusEnum;
import com.campus.runner.modules.eta.enums.EtaModelModeEnum;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

/**
 * ETA 规则计算引擎。
 *
 * 第一版是规则版，不调用外部 AI 模型。
 *
 * 计算思想：
 * 1. 下单前：取件点 -> 送达点。
 * 2. 已接单未取件：跑腿员当前位置 -> 取件点 -> 送达点。
 * 3. 已取件/配送中：跑腿员当前位置 -> 送达点。
 *
 * 计算公式：
 * 配送分钟数 = 距离公里数 * 每公里配送分钟数
 * 总分钟数 = 取件分钟数 + 配送分钟数
 *
 * 后续可升级：
 * 1. 高峰期系数。
 * 2. 天气系数。
 * 3. 跑腿员历史速度。
 * 4. AI 模型预测。
 */
@Component
@RequiredArgsConstructor
public class EtaRuleEngine {

    private final EtaDistanceCalculator distanceCalculator;

    /**
     * 执行 ETA 计算。
     */
    public EtaCalculateResult calculate(
            EtaConfig config,
            EtaContext context) {

        validateConfig(config);
        validateContext(context);

        LocalDateTime startTime =
                context.effectiveStartTime();

        DistancePlan distancePlan =
                calculateDistancePlan(context);

        int pickupMinutes =
                calculatePickupMinutes(
                        config,
                        context
                );

        int deliveryMinutes =
                calculateDeliveryMinutes(
                        config,
                        distancePlan.totalDistanceMeters()
                );

        int totalMinutes =
                Math.max(
                        1,
                        pickupMinutes + deliveryMinutes
                );

        int lowMinutes =
                Math.max(
                        1,
                        totalMinutes - Math.max(3, totalMinutes / 5)
                );

        int highMinutes =
                totalMinutes + Math.max(5, totalMinutes / 3);

        LocalDateTime predictedPickupAt =
                pickupMinutes > 0
                        ? startTime.plusMinutes(pickupMinutes)
                        : null;

        LocalDateTime predictedDeliveryAt =
                startTime.plusMinutes(totalMinutes);

        Map<String, Object> factors =
                buildFactors(
                        config,
                        context,
                        distancePlan,
                        pickupMinutes,
                        deliveryMinutes,
                        totalMinutes
                );

        return EtaCalculateResult.builder()
                .distanceMeters(
                        distancePlan.totalDistanceMeters()
                )
                .pickupMinutes(pickupMinutes)
                .deliveryMinutes(deliveryMinutes)
                .totalMinutes(totalMinutes)
                .confidenceLowMinutes(lowMinutes)
                .confidenceHighMinutes(highMinutes)
                .predictedPickupAt(predictedPickupAt)
                .predictedDeliveryAt(predictedDeliveryAt)
                .confidenceLevel(
                        confidenceLevel(context)
                )
                .modelMode(config.getModelMode())
                .modelVersion(
                        config.getActiveModelVersion()
                )
                .factors(factors)
                .build();
    }

    private DistancePlan calculateDistancePlan(
            EtaContext context) {

        int runnerToPickupDistance = 0;
        int pickupToDeliveryDistance = 0;
        int runnerToDeliveryDistance = 0;
        int totalDistance = 0;

        boolean hasRunnerLocation =
                distanceCalculator.hasCoordinate(
                        context.getRunnerLongitude(),
                        context.getRunnerLatitude()
                );

        boolean pickedUpOrDelivering =
                OrderStatusEnum.PICKED_UP.getCode()
                        .equals(context.getOrderStatus())
                        || OrderStatusEnum.DELIVERING.getCode()
                        .equals(context.getOrderStatus())
                        || OrderStatusEnum.WAIT_CONFIRM.getCode()
                        .equals(context.getOrderStatus());

        /*
         * 已取件或配送中：
         * 用跑腿员当前位置 -> 送达点。
         */
        if (hasRunnerLocation && pickedUpOrDelivering) {
            runnerToDeliveryDistance =
                    distanceCalculator.distanceMeters(
                            context.getRunnerLongitude(),
                            context.getRunnerLatitude(),
                            context.getDeliveryLongitude(),
                            context.getDeliveryLatitude()
                    );

            totalDistance =
                    runnerToDeliveryDistance;

            return new DistancePlan(
                    runnerToPickupDistance,
                    pickupToDeliveryDistance,
                    runnerToDeliveryDistance,
                    totalDistance,
                    "RUNNER_TO_DELIVERY"
            );
        }

        /*
         * 已接单但未取件：
         * 跑腿员当前位置 -> 取件点 -> 送达点。
         */
        if (hasRunnerLocation
                && OrderStatusEnum.ACCEPTED.getCode()
                .equals(context.getOrderStatus())) {

            runnerToPickupDistance =
                    distanceCalculator.distanceMeters(
                            context.getRunnerLongitude(),
                            context.getRunnerLatitude(),
                            context.getPickupLongitude(),
                            context.getPickupLatitude()
                    );

            pickupToDeliveryDistance =
                    distanceCalculator.distanceMeters(
                            context.getPickupLongitude(),
                            context.getPickupLatitude(),
                            context.getDeliveryLongitude(),
                            context.getDeliveryLatitude()
                    );

            totalDistance =
                    runnerToPickupDistance
                            + pickupToDeliveryDistance;

            return new DistancePlan(
                    runnerToPickupDistance,
                    pickupToDeliveryDistance,
                    runnerToDeliveryDistance,
                    totalDistance,
                    "RUNNER_TO_PICKUP_TO_DELIVERY"
            );
        }

        /*
         * 下单前或没有跑腿员位置：
         * 取件点 -> 送达点。
         */
        pickupToDeliveryDistance =
                distanceCalculator.distanceMeters(
                        context.getPickupLongitude(),
                        context.getPickupLatitude(),
                        context.getDeliveryLongitude(),
                        context.getDeliveryLatitude()
                );

        totalDistance =
                pickupToDeliveryDistance;

        return new DistancePlan(
                runnerToPickupDistance,
                pickupToDeliveryDistance,
                runnerToDeliveryDistance,
                totalDistance,
                "PICKUP_TO_DELIVERY"
        );
    }

    private int calculatePickupMinutes(
            EtaConfig config,
            EtaContext context) {

        /*
         * 已取件或配送中，不再计算取件等待时间。
         */
        if (OrderStatusEnum.PICKED_UP.getCode()
                .equals(context.getOrderStatus())
                || OrderStatusEnum.DELIVERING.getCode()
                .equals(context.getOrderStatus())
                || OrderStatusEnum.WAIT_CONFIRM.getCode()
                .equals(context.getOrderStatus())) {

            return 0;
        }

        Integer fallback =
                config.getFallbackPickupMinutes();

        return fallback == null
                ? 15
                : Math.max(0, fallback);
    }

    private int calculateDeliveryMinutes(
            EtaConfig config,
            Integer distanceMeters) {

        BigDecimal minutesPerKm =
                config.getFallbackDeliveryMinutesPerKm();

        if (minutesPerKm == null
                || minutesPerKm.compareTo(BigDecimal.ZERO) <= 0) {
            minutesPerKm =
                    new BigDecimal("12.00");
        }

        BigDecimal kilometers =
                new BigDecimal(
                        Math.max(
                                0,
                                distanceMeters == null
                                        ? 0
                                        : distanceMeters
                        )
                ).divide(
                        new BigDecimal("1000"),
                        4,
                        RoundingMode.HALF_UP
                );

        BigDecimal minutes =
                kilometers.multiply(minutesPerKm);

        return Math.max(
                1,
                minutes.setScale(
                        0,
                        RoundingMode.CEILING
                ).intValue()
        );
    }

    private String confidenceLevel(
            EtaContext context) {

        boolean hasRunnerLocation =
                distanceCalculator.hasCoordinate(
                        context.getRunnerLongitude(),
                        context.getRunnerLatitude()
                );

        if (hasRunnerLocation) {
            return "HIGH";
        }

        if (context.getOrderId() != null) {
            return "MEDIUM";
        }

        return "LOW";
    }

    private Map<String, Object> buildFactors(
            EtaConfig config,
            EtaContext context,
            DistancePlan distancePlan,
            int pickupMinutes,
            int deliveryMinutes,
            int totalMinutes) {

        Map<String, Object> factors =
                new TreeMap<>();

        factors.put(
                "modelMode",
                config.getModelMode()
        );

        factors.put(
                "modelVersion",
                config.getActiveModelVersion()
        );

        factors.put(
                "triggerType",
                context.getTriggerType()
        );

        factors.put(
                "orderStatus",
                context.getOrderStatus()
        );

        factors.put(
                "distancePlanType",
                distancePlan.planType()
        );

        factors.put(
                "runnerToPickupDistanceMeters",
                distancePlan.runnerToPickupDistanceMeters()
        );

        factors.put(
                "pickupToDeliveryDistanceMeters",
                distancePlan.pickupToDeliveryDistanceMeters()
        );

        factors.put(
                "runnerToDeliveryDistanceMeters",
                distancePlan.runnerToDeliveryDistanceMeters()
        );

        factors.put(
                "totalDistanceMeters",
                distancePlan.totalDistanceMeters()
        );

        factors.put(
                "fallbackPickupMinutes",
                config.getFallbackPickupMinutes()
        );

        factors.put(
                "fallbackDeliveryMinutesPerKm",
                config.getFallbackDeliveryMinutesPerKm()
        );

        factors.put(
                "pickupMinutes",
                pickupMinutes
        );

        factors.put(
                "deliveryMinutes",
                deliveryMinutes
        );

        factors.put(
                "totalMinutes",
                totalMinutes
        );

        factors.put(
                "hasRunnerLocation",
                distanceCalculator.hasCoordinate(
                        context.getRunnerLongitude(),
                        context.getRunnerLatitude()
                )
        );

        factors.put(
                "runnerLocationReportTime",
                context.getRunnerLocationReportTime()
        );

        return factors;
    }

    private void validateConfig(
            EtaConfig config) {

        if (config == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_NOT_FOUND
            );
        }

        if (!EtaEnabledStatusEnum.ENABLED
                .getCode()
                .equals(config.getEnabled())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "ETA配置未启用"
            );
        }

        if (!EtaModelModeEnum.isValid(
                config.getModelMode())) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "ETA模型模式不合法"
            );
        }

        if (config.getFallbackDeliveryMinutesPerKm() == null
                || config.getFallbackDeliveryMinutesPerKm()
                .compareTo(BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CONFIG_INVALID,
                    "兜底每公里配送分钟数必须大于0"
            );
        }
    }

    private void validateContext(
            EtaContext context) {

        if (context == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_CALCULATION_FAILED,
                    "ETA计算上下文不能为空"
            );
        }

        if (context.getPickupLocationId() == null
                || context.getDeliveryLocationId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.ETA_CALCULATION_FAILED,
                    "取件地点和送达地点不能为空"
            );
        }
    }

    /**
     * 距离计划。
     *
     * Java record 用来承载一组不可变中间结果。
     */
    private record DistancePlan(
            int runnerToPickupDistanceMeters,
            int pickupToDeliveryDistanceMeters,
            int runnerToDeliveryDistanceMeters,
            int totalDistanceMeters,
            String planType
    ) {
    }
}