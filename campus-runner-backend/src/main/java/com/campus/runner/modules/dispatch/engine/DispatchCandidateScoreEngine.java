package com.campus.runner.modules.dispatch.engine;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.TreeMap;

/**
 * 智能派单候选人评分引擎。
 *
 * 第一版规则模型：
 * totalScore =
 *   distanceScore * distanceWeight
 * + ratingScore   * ratingWeight
 * + creditScore   * creditWeight
 * + activityScore * activityWeight
 *
 * 说明：
 * 1. 距离越近，分数越高。
 * 2. 评分越高，分数越高。
 * 3. 取消/投诉越少，信用分越高。
 * 4. 完成单数越多，活跃度越高。
 *
 * 后续可以把这里替换为 ML 模型、规则引擎、强化学习等。
 */
@Component
@RequiredArgsConstructor
public class DispatchCandidateScoreEngine {

    private static final BigDecimal ZERO =
            BigDecimal.ZERO.setScale(
                    4,
                    RoundingMode.HALF_UP
            );

    private static final BigDecimal HUNDRED =
            BigDecimal.valueOf(100)
                    .setScale(
                            4,
                            RoundingMode.HALF_UP
                    );

    private static final BigDecimal DEFAULT_UNKNOWN_DISTANCE_SCORE =
            BigDecimal.valueOf(30)
                    .setScale(
                            4,
                            RoundingMode.HALF_UP
                    );

    private final DispatchDistanceCalculator distanceCalculator;

    private final ObjectMapper objectMapper;

    /**
     * 计算候选人评分。
     */
    public DispatchCandidateScoreResult calculate(
            DispatchCandidateScoreContext context) {

        validateContext(context);

        DispatchConfig config =
                context.getConfig();

        RunnerProfile runner =
                context.getRunnerProfile();

        BigDecimal distanceMeters =
                calculateRunnerToPickupDistance(context);

        BigDecimal distanceScore =
                calculateDistanceScore(
                        distanceMeters,
                        config.getMaxDispatchDistanceMeters()
                );

        BigDecimal ratingScore =
                calculateRatingScore(
                        runner.getRating()
                );

        BigDecimal creditScore =
                calculateCreditScore(
                        runner.getCancelCount(),
                        runner.getComplaintCount()
                );

        BigDecimal activityScore =
                calculateActivityScore(
                        runner.getCompletedOrders()
                );

        Weight weight =
                normalizeWeight(config);

        BigDecimal totalScore =
                weighted(
                        distanceScore,
                        weight.distanceWeight()
                ).add(
                        weighted(
                                ratingScore,
                                weight.ratingWeight()
                        )
                ).add(
                        weighted(
                                creditScore,
                                weight.creditWeight()
                        )
                ).add(
                        weighted(
                                activityScore,
                                weight.activityWeight()
                        )
                ).setScale(
                        4,
                        RoundingMode.HALF_UP
                );

        Boolean withinDistance =
                isWithinDispatchDistance(
                        distanceMeters,
                        config.getMaxDispatchDistanceMeters()
                );

        String reasonText =
                buildReasonText(
                        distanceMeters,
                        totalScore
                );

        String scoreDetailJson =
                buildScoreDetailJson(
                        distanceMeters,
                        distanceScore,
                        ratingScore,
                        creditScore,
                        activityScore,
                        totalScore,
                        weight,
                        withinDistance
                );

        return DispatchCandidateScoreResult.builder()
                .runnerId(runner.getUserId())
                .runnerName(runner.getRealName())
                .runnerPhone(runner.getPhone())
                .distanceMeters(distanceMeters)
                .distanceScore(distanceScore)
                .ratingScore(ratingScore)
                .creditScore(creditScore)
                .activityScore(activityScore)
                .totalScore(totalScore)
                .withinDispatchDistance(withinDistance)
                .reasonText(reasonText)
                .scoreDetailJson(scoreDetailJson)
                .build();
    }

    private void validateContext(
            DispatchCandidateScoreContext context) {

        if (context == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CANDIDATE_CALC_FAILED,
                    "派单评分上下文不能为空"
            );
        }

        if (context.getConfig() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_NOT_FOUND,
                    "派单配置不能为空"
            );
        }

        if (context.getOrder() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_NOT_FOUND,
                    "派单订单不能为空"
            );
        }

        if (context.getPickupLocation() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取件地点不能为空"
            );
        }

        if (context.getRunnerProfile() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_NOT_FOUND,
                    "跑腿员档案不能为空"
            );
        }
    }

    /**
     * 计算跑腿员到取件点距离。
     *
     * 优先级：
     * 1. 跑腿员最近一次位置。
     * 2. 跑腿员宿舍楼位置。
     * 3. 都没有则返回 null，并给一个较低距离分。
     */
    private BigDecimal calculateRunnerToPickupDistance(
            DispatchCandidateScoreContext context) {

        CampusLocationDict pickup =
                context.getPickupLocation();

        RunnerLocationLatest latest =
                context.getRunnerLatestLocation();

        if (latest != null
                && latest.getLongitude() != null
                && latest.getLatitude() != null) {

            return distanceCalculator.distanceMeters(
                    latest.getLongitude(),
                    latest.getLatitude(),
                    pickup.getLongitude(),
                    pickup.getLatitude()
            );
        }

        CampusLocationDict dorm =
                context.getRunnerDormLocation();

        if (dorm != null
                && dorm.getLongitude() != null
                && dorm.getLatitude() != null) {

            return distanceCalculator.distanceMeters(
                    dorm.getLongitude(),
                    dorm.getLatitude(),
                    pickup.getLongitude(),
                    pickup.getLatitude()
            );
        }

        return null;
    }

    private BigDecimal calculateDistanceScore(
            BigDecimal distanceMeters,
            Integer maxDistanceMeters) {

        if (distanceMeters == null) {
            return DEFAULT_UNKNOWN_DISTANCE_SCORE;
        }

        int maxDistance =
                maxDistanceMeters == null || maxDistanceMeters <= 0
                        ? 3000
                        : maxDistanceMeters;

        BigDecimal ratio =
                distanceMeters.divide(
                        BigDecimal.valueOf(maxDistance),
                        6,
                        RoundingMode.HALF_UP
                );

        BigDecimal score =
                HUNDRED.subtract(
                        ratio.multiply(HUNDRED)
                );

        return clamp(score);
    }

    private BigDecimal calculateRatingScore(
            BigDecimal rating) {

        if (rating == null) {
            return BigDecimal.valueOf(80)
                    .setScale(
                            4,
                            RoundingMode.HALF_UP
                    );
        }

        BigDecimal score =
                rating.divide(
                        BigDecimal.valueOf(5),
                        6,
                        RoundingMode.HALF_UP
                ).multiply(HUNDRED);

        return clamp(score);
    }

    /**
     * 信用/履约分。
     *
     * 第一版没有直接读取信用账户，
     * 先用 runner_profile 中的取消次数、投诉次数做降级评分。
     */
    private BigDecimal calculateCreditScore(
            Integer cancelCount,
            Integer complaintCount) {

        int cancel =
                cancelCount == null ? 0 : cancelCount;

        int complaint =
                complaintCount == null ? 0 : complaintCount;

        BigDecimal penalty =
                BigDecimal.valueOf(cancel)
                        .multiply(BigDecimal.valueOf(5))
                        .add(
                                BigDecimal.valueOf(complaint)
                                        .multiply(BigDecimal.valueOf(10))
                        );

        return clamp(
                HUNDRED.subtract(penalty)
        );
    }

    /**
     * 活跃度得分。
     *
     * 新跑腿员给 50 分基础分，完成单越多越高。
     */
    private BigDecimal calculateActivityScore(
            Integer completedOrders) {

        int completed =
                completedOrders == null ? 0 : completedOrders;

        BigDecimal score =
                BigDecimal.valueOf(50)
                        .add(
                                BigDecimal.valueOf(completed)
                        );

        return clamp(score);
    }

    private Boolean isWithinDispatchDistance(
            BigDecimal distanceMeters,
            Integer maxDistanceMeters) {

        /*
         * 没有位置数据时不直接淘汰，
         * 但距离分会比较低。
         */
        if (distanceMeters == null) {
            return true;
        }

        int maxDistance =
                maxDistanceMeters == null || maxDistanceMeters <= 0
                        ? 3000
                        : maxDistanceMeters;

        return distanceMeters.compareTo(
                BigDecimal.valueOf(maxDistance)
        ) <= 0;
    }

    private String buildReasonText(
            BigDecimal distanceMeters,
            BigDecimal totalScore) {

        if (distanceMeters == null) {
            return "综合评分 "
                    + totalScore
                    + "，暂无最近位置，按历史表现推荐";
        }

        return "距离取件点约 "
                + distanceMeters.setScale(
                0,
                RoundingMode.HALF_UP
        )
                + " 米，综合评分 "
                + totalScore;
    }

    private String buildScoreDetailJson(
            BigDecimal distanceMeters,
            BigDecimal distanceScore,
            BigDecimal ratingScore,
            BigDecimal creditScore,
            BigDecimal activityScore,
            BigDecimal totalScore,
            Weight weight,
            Boolean withinDistance) {

        Map<String, Object> detail =
                new TreeMap<>();

        detail.put("distanceMeters", distanceMeters);
        detail.put("distanceScore", distanceScore);
        detail.put("ratingScore", ratingScore);
        detail.put("creditScore", creditScore);
        detail.put("activityScore", activityScore);
        detail.put("totalScore", totalScore);
        detail.put("withinDistance", withinDistance);

        detail.put("distanceWeight", weight.distanceWeight());
        detail.put("ratingWeight", weight.ratingWeight());
        detail.put("creditWeight", weight.creditWeight());
        detail.put("activityWeight", weight.activityWeight());

        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "派单评分明细序列化失败"
            );
        }
    }

    private Weight normalizeWeight(
            DispatchConfig config) {

        BigDecimal distanceWeight =
                safeWeight(config.getDistanceWeight());

        BigDecimal ratingWeight =
                safeWeight(config.getRatingWeight());

        BigDecimal creditWeight =
                safeWeight(config.getCreditWeight());

        BigDecimal activityWeight =
                safeWeight(config.getActivityWeight());

        BigDecimal sum =
                distanceWeight
                        .add(ratingWeight)
                        .add(creditWeight)
                        .add(activityWeight);

        if (sum.compareTo(BigDecimal.ZERO) <= 0) {
            return new Weight(
                    BigDecimal.valueOf(0.4),
                    BigDecimal.valueOf(0.2),
                    BigDecimal.valueOf(0.2),
                    BigDecimal.valueOf(0.2)
            );
        }

        return new Weight(
                distanceWeight.divide(
                        sum,
                        6,
                        RoundingMode.HALF_UP
                ),
                ratingWeight.divide(
                        sum,
                        6,
                        RoundingMode.HALF_UP
                ),
                creditWeight.divide(
                        sum,
                        6,
                        RoundingMode.HALF_UP
                ),
                activityWeight.divide(
                        sum,
                        6,
                        RoundingMode.HALF_UP
                )
        );
    }

    private BigDecimal weighted(
            BigDecimal score,
            BigDecimal weight) {

        return score.multiply(weight)
                .setScale(
                        4,
                        RoundingMode.HALF_UP
                );
    }

    private BigDecimal safeWeight(
            BigDecimal value) {

        if (value == null
                || value.compareTo(BigDecimal.ZERO) < 0) {
            return BigDecimal.ZERO;
        }

        return value;
    }

    private BigDecimal clamp(
            BigDecimal value) {

        if (value == null) {
            return ZERO;
        }

        if (value.compareTo(BigDecimal.ZERO) < 0) {
            return ZERO;
        }

        if (value.compareTo(HUNDRED) > 0) {
            return HUNDRED;
        }

        return value.setScale(
                4,
                RoundingMode.HALF_UP
        );
    }

    private record Weight(
            BigDecimal distanceWeight,
            BigDecimal ratingWeight,
            BigDecimal creditWeight,
            BigDecimal activityWeight
    ) {
    }
}