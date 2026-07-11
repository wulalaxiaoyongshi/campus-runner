package com.campus.runner.modules.dispatch.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 分页查询派单任务请求。
 *
 * 对应接口：
 * GET /admin-api/v1/dispatch/tasks
 */
@Data
public class DispatchTaskPageQueryDTO {

    @Min(value = 1, message = "pageNo不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize不能小于1")
    @Max(value = 100, message = "pageSize不能超过100")
    private Long pageSize = 10L;

    /**
     * 派单任务编号。
     */
    @Size(max = 64, message = "taskNo长度不能超过64")
    private String taskNo;

    /**
     * 订单编号。
     */
    @Size(max = 64, message = "orderNo长度不能超过64")
    private String orderNo;

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 派单类型：AUTO、MANUAL、RETRY。
     */
    @Size(max = 32, message = "dispatchType长度不能超过32")
    private String dispatchType;

    /**
     * 任务状态。
     */
    private Integer taskStatus;

    /**
     * 选中的跑腿员 ID。
     */
    private Long selectedRunnerId;

    /**
     * 开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}