package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台订单分页查询参数。
 *
 * 对应接口：
 * GET /admin-api/v1/orders
 */
@Data
public class AdminOrderPageQueryDTO {

    @Min(value = 1, message = "pageNo 不能小于 1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 下单用户 ID。
     */
    private Long userId;

    /**
     * 跑腿员用户 ID。
     */
    private Long runnerId;

    /**
     * 分类 ID。
     */
    private Long categoryId;

    /**
     * 订单状态。
     */
    private Integer orderStatus;

    /**
     * 支付状态。
     */
    private Integer payStatus;

    /**
     * 资金状态。
     */
    private Integer fundStatus;

    /**
     * 联系人手机号。
     */
    private String contactPhone;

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