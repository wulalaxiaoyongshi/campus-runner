package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * App 查询我的订单分页参数。
 *
 * 对应接口：
 * GET /app-api/v1/orders
 */
@Data
public class AppOrderPageQueryDTO {

    @Min(value = 1, message = "pageNo 不能小于 1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * 订单状态。
     */
    private Integer orderStatus;

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 创建开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 创建结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}