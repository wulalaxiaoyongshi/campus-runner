package com.campus.runner.modules.dispatch.service;

/**
 * 派单推荐生命周期联动 Service。
 *
 * 作用：
 * 当订单状态发生变化时，同步维护推荐记录和 Redis 缓存。
 */
public interface DispatchRecommendationLifecycleService {

    /** Bounded bulk path exclusively for an active runner accept transaction. */
    void afterRunnerAcceptedBatch(Long orderId, Long runnerId);

    /**
     * 订单已经被某个跑腿员接走。
     *
     * 使用场景：
     * 1. 跑腿员主动接单成功。
     * 2. 后台人工派单成功。
     * 3. 系统自动派单成功。
     */
    void afterOrderAssigned(
            Long orderId,
            Long runnerId
    );

    /**
     * 订单已经不适合继续推荐。
     *
     * 使用场景：
     * 1. 用户取消订单。
     * 2. 管理员取消订单。
     * 3. 订单关闭。
     * 4. 订单支付超时关闭。
     */
    void afterOrderNoLongerRecommendable(
            Long orderId
    );
}
