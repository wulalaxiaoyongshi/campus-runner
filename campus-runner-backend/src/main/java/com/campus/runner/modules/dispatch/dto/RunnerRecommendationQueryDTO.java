package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 小程序端查询个性化订单推荐请求。
 *
 * 对应接口：
 * GET /app-api/v1/runner/order-recommendations
 */
@Data
public class RunnerRecommendationQueryDTO {

    /**
     * 返回数量。
     */
    @Min(value = 1, message = "limit不能小于1")
    @Max(value = 50, message = "limit不能超过50")
    private Integer limit = 10;

    /**
     * 是否强制刷新。
     *
     * false：优先读取 Redis 推荐缓存。
     * true：重新计算推荐订单。
     */
    private Boolean refresh = false;
}