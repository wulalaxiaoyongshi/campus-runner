package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 派单操作结果 VO。
 *
 * 用于：
 * 1. 启动自动派单
 * 2. 人工分派
 * 3. 重试派单任务
 */
@Data
public class DispatchOperationVO {

    private Long orderId;

    private String orderNo;

    private Long taskId;

    private String taskNo;

    private String dispatchType;

    private Integer taskStatus;

    private String taskStatusName;

    private Long selectedRunnerId;

    private String selectedRunnerName;

    private String operationDesc;

    private LocalDateTime operationTime;
}