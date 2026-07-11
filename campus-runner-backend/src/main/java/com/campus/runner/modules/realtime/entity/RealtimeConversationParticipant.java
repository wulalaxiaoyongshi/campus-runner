package com.campus.runner.modules.realtime.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 会话参与人实体。
 *
 * 对应表：realtime_conversation_participant
 */
@Data
@TableName("realtime_conversation_participant")
public class RealtimeConversationParticipant implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long conversationId;

    private String conversationNo;

    /**
     * USER / RUNNER / ADMIN / SYSTEM
     */
    private String participantType;

    private Long participantId;

    private String participantNameSnapshot;

    private String avatarUrlSnapshot;

    private Long lastReadMessageId;

    private String lastReadMessageNo;

    private LocalDateTime lastReadTime;

    private Integer unreadCount;

    /**
     * ACTIVE / LEFT / MUTED
     */
    private String participantStatus;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}