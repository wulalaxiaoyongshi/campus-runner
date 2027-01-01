package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("ai_complaint_analysis")
public class AiComplaintAnalysis implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String analysisNo;
    private Long schoolId;
    private Long campusId;
    private Long complaintId;
    private Long orderId;
    private Long draftOwnerId;
    private String requestId;
    private String requestHash;
    private String scene;
    private String analysisStatus;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String activeGenerationKey;
    private String inputSnapshotJson;
    private String summary;
    private Integer suggestedComplaintType;
    private String keyIssuesJson;
    private String timelineJson;
    private String missingEvidenceJson;
    private String riskSignalsJson;
    private String suggestedText;
    private String recommendedActionsJson;
    private BigDecimal confidence;
    private String disclaimer;
    private String ragSourcesJson;
    private String modelProfileCode;
    private String modelName;
    private Integer inputTokens;
    private Integer outputTokens;
    private Long latencyMs;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String failReason;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rawResponseExcerpt;
    private Integer versionNo;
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
