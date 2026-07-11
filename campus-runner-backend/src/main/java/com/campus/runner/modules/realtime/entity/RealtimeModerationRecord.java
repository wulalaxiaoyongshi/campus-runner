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
 * 实时会话后台处置记录实体。
 *
 * 对应表：realtime_moderation_record
 */
@Data
@TableName("realtime_moderation_record")
public class RealtimeModerationRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long conversationId;

    private String conversationNo;

    private Long messageId;

    private String messageNo;

    /**
     * MUTE / UNMUTE / CLOSE / HIDE_MESSAGE / RESTORE_MESSAGE / WARN
     */
    private String moderationType;

    private String beforeStatus;

    private String afterStatus;

    private String reason;

    private Long adminId;

    private String adminNameSnapshot;

    /**
     * JSON 字段，Java 里先用 String。
     */
    private String snapshotJson;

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