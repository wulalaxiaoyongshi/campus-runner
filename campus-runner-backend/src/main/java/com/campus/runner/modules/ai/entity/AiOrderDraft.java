package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("ai_order_draft")
public class AiOrderDraft implements Serializable {
    @Serial private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String draftNo;
    private Long schoolId;
    private Long campusId;
    private Long userId;
    private String requestId;
    private String requestHash;
    private String idempotencyKey;
    private String originalText;
    private String contextJson;
    private String semanticJson;
    private String normalizedOrderJson;
    private String slotsJson;
    private String missingSlotsJson;
    private String clarificationHistoryJson;
    private String clarificationQuestion;
    private String draftStatus;
    private Long quoteId;
    private Long confirmedOrderId;
    private LocalDateTime expiresAt;
    private String processingToken;
    private String modelProfileCode;
    private String modelName;
    private Integer promptVersion;
    private Integer inputTokens;
    private Integer outputTokens;
    private Long latencyMs;
    private String failReason;
    private Long version;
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
