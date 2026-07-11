package com.campus.runner.modules.dispatch.cache;

import org.springframework.stereotype.Component;

/**
 * 智能派单 Redis Key 构造器。
 *
 * 统一管理 Redis Key，避免业务代码里到处写魔法字符串。
 */
@Component
public class DispatchRedisKeyBuilder {

    /**
     * 派单配置缓存。
     */
    public String configKey(
            Long schoolId,
            Long campusId) {

        return "DISPATCH:CONFIG:"
                + schoolId
                + ":"
                + campusId;
    }

    /**
     * 订单候选跑腿员缓存。
     */
    public String candidateKey(
            Long orderId,
            Integer limit) {

        return "DISPATCH:CANDIDATES:"
                + orderId
                + ":"
                + limit;
    }

    /**
     * 跑腿员推荐订单缓存。
     */
    public String recommendationKey(
            Long runnerId,
            Integer limit) {

        return "DISPATCH:RECOMMENDATIONS:"
                + runnerId
                + ":"
                + limit;
    }

    /**
     * 订单派单锁。
     *
     * 作用：
     * 防止同一个订单短时间内重复启动自动派单。
     */
    public String dispatchLockKey(
            Long orderId) {

        return "DISPATCH:ORDER_LOCK:"
                + orderId;
    }

    /**
     * 推荐反馈锁。
     *
     * 作用：
     * 防止同一个跑腿员对同一条推荐短时间重复提交反馈。
     */
    public String feedbackLockKey(
            Long runnerId,
            Long recommendationId) {

        return "DISPATCH:FEEDBACK_LOCK:"
                + runnerId
                + ":"
                + recommendationId;
    }

    /**
     * 派单任务进度缓存。
     */
    public String taskProgressKey(
            String taskNo) {

        return "DISPATCH:TASK_PROGRESS:"
                + taskNo;
    }

    /**
     * 订单候选跑腿员缓存前缀。
     *
     * 用于删除某个订单下所有 limit 的候选缓存。
     */
    public String candidatePrefix(
            Long orderId) {

        return "DISPATCH:CANDIDATES:"
                + orderId
                + ":";
    }

    /**
     * 跑腿员推荐订单缓存前缀。
     *
     * 用于删除某个跑腿员下所有 limit 的推荐缓存。
     */
    public String recommendationPrefix(
            Long runnerId) {

        return "DISPATCH:RECOMMENDATIONS:"
                + runnerId
                + ":";
    }
}