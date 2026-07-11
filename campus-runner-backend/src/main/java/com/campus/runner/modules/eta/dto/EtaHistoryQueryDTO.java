package com.campus.runner.modules.eta.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * App 查询订单 ETA 历史请求参数。
 *
 * 对应接口：
 * GET /app-api/v1/orders/{orderId}/eta-history
 */
@Data
public class EtaHistoryQueryDTO {

    /**
     * 开始时间。
     *
     * 前端格式：
     * 2026-07-03 12:30:00
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 结束时间。
     *
     * 前端格式：
     * 2026-07-03 13:30:00
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 最多返回多少条。
     */
    @Min(value = 1, message = "limit必须大于等于1")
    @Max(value = 100, message = "limit不能超过100")
    private Long limit = 20L;
}