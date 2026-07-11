package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * P12 知识库索引 MQ 消费结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeIndexConsumeResultVO {

    private Boolean success;

    /**
     * 是否跳过。
     *
     * 例如：
     * 1. 任务已经成功；
     * 2. 任务已经取消；
     * 3. 消息重复投递。
     */
    private Boolean skipped;

    private Long jobId;

    private String jobNo;

    private Long documentId;

    private String documentNo;

    private Long versionId;

    private String jobType;

    private Integer jobStatus;

    private String jobStatusName;

    private Integer totalChunks;

    private Integer successChunks;

    private Integer failedChunks;

    private String message;
}