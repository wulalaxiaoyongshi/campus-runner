package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P11 AI 工具调用日志 VO。
 *
 * 注意：
 * inputJsonMasked 和 resultJsonMasked 是脱敏后的内容。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiToolCallLogVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String toolCallId;

    private Long sessionId;

    private Long messageId;

    private Long userId;

    private Long adminId;

    private String scene;

    private String sceneName;

    private String toolName;

    private String inputJsonMasked;

    private String resultJsonMasked;

    private Integer callStatus;

    private String callStatusName;

    private Long durationMs;

    private String errorCode;

    private String errorMessage;

    private String traceId;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}