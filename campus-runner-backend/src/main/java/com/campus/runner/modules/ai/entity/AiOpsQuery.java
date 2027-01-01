package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ai_ops_query")
public class AiOpsQuery implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String queryNo;
    private Long sessionId;
    private Long adminId;
    private Long schoolId;
    private Long campusId;
    private String question;
    private String status;
    private String answer;
    private String answerPreview;
    private String planJson;
    private String metricsJson;
    private String filtersJson;
    private String chartSpecJson;
    private String seriesJson;
    private LocalDateTime dataAsOf;
    private BigDecimal confidence;
    private String limitationsJson;
    private String toolCallsJson;
    private String modelProfileCode;
    private String modelName;
    private Integer promptVersion;
    private Integer inputTokens;
    private Integer outputTokens;
    private Integer streamMode;
    private String processingToken;
    private LocalDateTime processingExpireTime;
    private String requestId;
    private String idempotencyKey;
    private String requestHash;
    private String traceId;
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
