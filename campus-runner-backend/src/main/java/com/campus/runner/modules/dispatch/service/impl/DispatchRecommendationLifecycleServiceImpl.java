package com.campus.runner.modules.dispatch.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.dispatch.entity.RunnerOrderRecommendation;
import com.campus.runner.modules.dispatch.enums.RecommendationStatusEnum;
import com.campus.runner.modules.dispatch.mapper.RunnerOrderRecommendationMapper;
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 派单推荐生命周期联动 Service 实现。
 */
@Service
@RequiredArgsConstructor
public class DispatchRecommendationLifecycleServiceImpl
        implements DispatchRecommendationLifecycleService {

    private static final Long NOT_DELETED = 0L;

    private final RunnerOrderRecommendationMapper recommendationMapper;

    private final DispatchCacheService dispatchCacheService;

    @Override
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public void afterRunnerAcceptedBatch(Long orderId, Long runnerId) {
        List<RunnerOrderRecommendation> rows = recommendationMapper.selectByOrderId(orderId);
        var expired = new java.util.ArrayList<Long>();
        var runners = new java.util.LinkedHashSet<Long>();
        for (var row : rows) {
            if (row == null || row.getId() == null) continue;
            if (runnerId.equals(row.getRunnerId())) {
                updateRecommendationStatus(row, RecommendationStatusEnum.ACCEPTED.getCode(), runnerId);
            } else if (canExpire(row.getRecommendStatus())) {
                expired.add(row.getId());
            }
            if (row.getRunnerId() != null) runners.add(row.getRunnerId());
        }
        for (int i = 0; i < expired.size(); i += 100) {
            var update = new LambdaUpdateWrapper<RunnerOrderRecommendation>()
                    .in(RunnerOrderRecommendation::getId, expired.subList(i, Math.min(i + 100, expired.size())))
                    .eq(RunnerOrderRecommendation::getOrderId, orderId)
                    .eq(RunnerOrderRecommendation::getDeleted, NOT_DELETED)
                    .in(RunnerOrderRecommendation::getRecommendStatus,
                            RecommendationStatusEnum.VALID.getCode(), RecommendationStatusEnum.CLICKED.getCode())
                    .set(RunnerOrderRecommendation::getRecommendStatus, RecommendationStatusEnum.EXPIRED.getCode())
                    .set(RunnerOrderRecommendation::getUpdateUser, runnerId)
                    .setSql("version = version + 1");
            recommendationMapper.update(null, update);
        }
        dispatchCacheService.evictRecommendationPages(runners);
        dispatchCacheService.evictAllCandidateListByOrder(orderId);
        dispatchCacheService.evictDispatchLock(orderId);
    }

    /**
     * 订单被接走后：
     *
     * 1. 接单跑腿员对应的推荐记录改成“已接单”。
     * 2. 其他跑腿员对应的推荐记录改成“已过期”。
     * 3. 清理这些跑腿员的推荐缓存。
     * 4. 清理这个订单的候选人缓存。
     * 5. 清理这个订单的派单锁。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void afterOrderAssigned(
            Long orderId,
            Long runnerId) {

        if (orderId == null || orderId <= 0) {
            return;
        }

        List<RunnerOrderRecommendation> recommendations =
                recommendationMapper.selectByOrderId(orderId);

        for (RunnerOrderRecommendation recommendation : recommendations) {
            if (recommendation == null
                    || recommendation.getId() == null) {
                continue;
            }

            if (runnerId != null
                    && runnerId.equals(
                    recommendation.getRunnerId())) {

                updateRecommendationStatus(
                        recommendation,
                        RecommendationStatusEnum.ACCEPTED.getCode(),
                        runnerId
                );

            } else if (canExpire(recommendation.getRecommendStatus())) {

                updateRecommendationStatus(
                        recommendation,
                        RecommendationStatusEnum.EXPIRED.getCode(),
                        runnerId == null ? 0L : runnerId
                );
            }

            dispatchCacheService.evictAllRecommendationListByRunner(
                    recommendation.getRunnerId()
            );
        }

        dispatchCacheService.evictAllCandidateListByOrder(orderId);

        dispatchCacheService.evictDispatchLock(orderId);
    }

    /**
     * 订单取消/关闭后：
     *
     * 1. 推荐记录如果还是有效或已点击，就改成已过期。
     * 2. 清理相关跑腿员推荐缓存。
     * 3. 清理订单候选缓存。
     * 4. 清理订单派单锁。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void afterOrderNoLongerRecommendable(
            Long orderId) {

        if (orderId == null || orderId <= 0) {
            return;
        }

        List<RunnerOrderRecommendation> recommendations =
                recommendationMapper.selectByOrderId(orderId);

        for (RunnerOrderRecommendation recommendation : recommendations) {
            if (recommendation == null
                    || recommendation.getId() == null) {
                continue;
            }

            if (canExpire(
                    recommendation.getRecommendStatus())) {

                updateRecommendationStatus(
                        recommendation,
                        RecommendationStatusEnum.EXPIRED.getCode(),
                        0L
                );
            }

            dispatchCacheService.evictAllRecommendationListByRunner(
                    recommendation.getRunnerId()
            );
        }

        dispatchCacheService.evictAllCandidateListByOrder(orderId);

        dispatchCacheService.evictDispatchLock(orderId);
    }

    private void updateRecommendationStatus(
            RunnerOrderRecommendation recommendation,
            Integer newStatus,
            Long operatorId) {

        if (newStatus == null) {
            return;
        }

        if (newStatus.equals(
                recommendation.getRecommendStatus())) {
            return;
        }

        LambdaUpdateWrapper<RunnerOrderRecommendation> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RunnerOrderRecommendation::getId,
                recommendation.getId()
        );

        wrapper.eq(
                RunnerOrderRecommendation::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RunnerOrderRecommendation::getRecommendStatus,
                newStatus
        );

        wrapper.set(
                RunnerOrderRecommendation::getUpdateUser,
                operatorId == null ? 0L : operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        recommendationMapper.update(
                null,
                wrapper
        );
    }

    /**
     * 只有“有效”和“已点击”的推荐可以过期。
     *
     * 已忽略、已接单、已过期的记录不再反复改状态。
     */
    private boolean canExpire(
            Integer status) {

        return RecommendationStatusEnum.VALID
                .getCode()
                .equals(status)
                || RecommendationStatusEnum.CLICKED
                .getCode()
                .equals(status);
    }
}
