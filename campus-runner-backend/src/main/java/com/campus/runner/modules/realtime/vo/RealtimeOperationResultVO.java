package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 实时模块操作结果 VO。
 */
@Data
@Builder
public class RealtimeOperationResultVO {

    private Long conversationId;

    private String conversationNo;

    private Long messageId;

    private String messageNo;

    private String beforeStatus;

    private String afterStatus;

    private LocalDateTime operationTime;

    private String message;
}