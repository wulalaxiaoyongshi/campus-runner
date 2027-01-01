package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("ai_tool_call_log")
public class AiToolCallLog implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private Long schoolId;
    private Long campusId;
    private String toolCallId;
    private Long sessionId;
    private Long relatedQueryId;
    private Long messageId;
    private Long userId;
    private Long adminId;
    private String scene;
    private String toolName;
    private String inputJsonMasked;
    private String resultJsonMasked;
    private Integer callStatus;
    private Long durationMs;
    private String errorCode;
    private String errorMessage;
    private String traceId;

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
