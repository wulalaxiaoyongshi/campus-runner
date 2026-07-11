package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识库索引任务 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiIndexJobVO {

    private Long id;

    private String jobNo;

    private Long documentId;

    private Long versionId;

    private String jobType;

    private String jobTypeName;

    private Integer jobStatus;

    private String jobStatusName;

    private String embeddingModel;

    private String vectorCollection;

    private String chunkStrategyJson;

    private Integer totalChunks;

    private Integer successChunks;

    private Integer failedChunks;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private LocalDateTime startTime;

    private LocalDateTime finishTime;

    private String errorCode;

    private String errorMessage;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}