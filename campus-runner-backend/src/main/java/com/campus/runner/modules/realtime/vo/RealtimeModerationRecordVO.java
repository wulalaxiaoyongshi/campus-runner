package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 实时会话后台处置记录 VO。
 */
@Data
@Builder
public class RealtimeModerationRecordVO {

    private Long id;

    private Long conversationId;

    private String conversationNo;

    private Long messageId;

    private String messageNo;

    private String moderationType;

    private String moderationTypeText;

    private String beforeStatus;

    private String afterStatus;

    private String reason;

    private Long adminId;

    private String adminNameSnapshot;

    private String snapshotJson;

    private LocalDateTime createTime;
}