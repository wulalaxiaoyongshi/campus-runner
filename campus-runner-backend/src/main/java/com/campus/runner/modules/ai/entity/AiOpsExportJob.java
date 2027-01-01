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
@TableName("ai_ops_export_job")
public class AiOpsExportJob implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String jobNo;
    private Long queryId;
    private Long adminId;
    private Long schoolId;
    private Long campusId;
    private String requestId;
    private String idempotencyKey;
    private String requestHash;
    private String traceId;
    private String format;
    private Integer includeChart;
    private String jobStatus;
    private Integer progress;
    private Integer retryCount;
    private Integer maxRetryCount;
    private LocalDateTime nextRetryTime;
    private String processingToken;
    private LocalDateTime processingExpireTime;
    private LocalDateTime startTime;
    private Long fileId;
    private Long outboxEventId;
    private String errorCode;
    private String errorMessage;
    private LocalDateTime finishTime;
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
