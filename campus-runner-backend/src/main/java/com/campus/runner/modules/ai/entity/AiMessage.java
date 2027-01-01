package com.campus.runner.modules.ai.entity;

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

@Data
@TableName("ai_message")
public class AiMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long schoolId;
    private Long campusId;
    private String messageNo;
    private Long sessionId;
    private String sessionNo;
    private Long userId;
    private Long adminId;
    private String role;
    private String contentType;
    private String content;
    private String contentPreview;
    private String fileIdsJson;
    private String messageStatus;
    private String requestId;
    private String idempotencyKey;
    private String requestHash;
    private String citationsJson;
    private String toolCallsJson;
    private String suggestedQuestionsJson;
    private Integer tokenCount;
    private Long latencyMs;
    private String errorCode;
    private String errorMessage;
    private Integer version;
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
