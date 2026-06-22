package com.campus.runner.modules.timeout.dto;

import org.springframework.format.annotation.DateTimeFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单超时任务分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/order-timeout-tasks
 */
@Data
public class OrderTimeoutTaskPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    /**
     * 任务编号。
     */
    private String taskNo;

    /**
     * 规则编码。
     */
    private String ruleCode;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 任务状态。
     */
    private Integer taskStatus;

    /**
     * 超时动作。
     */
    private Integer timeoutAction;

    /**
     * 是否只看未完成任务。
     */
    private Boolean onlyUnfinished;

    /**
     * 超时开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 超时结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}