package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识切片 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeChunkVO {

    private Long id;

    private Long documentId;

    private Long versionId;

    private Integer chunkNo;

    private String chunkHash;

    private String chunkContent;

    private Integer tokenCount;

    private String metadataJson;

    private String embeddingModel;

    private String vectorCollection;

    private String vectorPointId;

    private Integer vectorStatus;

    private String vectorStatusName;

    private LocalDateTime indexedTime;

    private String errorMessage;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}