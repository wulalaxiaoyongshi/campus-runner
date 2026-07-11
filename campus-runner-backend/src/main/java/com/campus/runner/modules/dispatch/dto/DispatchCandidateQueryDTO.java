package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 计算订单候选跑腿员请求参数。
 *
 * 对应接口：
 * GET /admin-api/v1/dispatch/orders/{orderId}/candidates
 */
@Data
public class DispatchCandidateQueryDTO {

    /**
     * 返回候选人数。
     */
    @Min(value = 1, message = "limit不能小于1")
    @Max(value = 100, message = "limit不能超过100")
    private Integer limit = 10;

    /**
     * 是否强制刷新。
     *
     * false：优先读 Redis 候选缓存。
     * true：重新计算候选人。
     */
    private Boolean refresh = false;
}