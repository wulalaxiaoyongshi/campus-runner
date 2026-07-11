package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识文档版本 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeVersionVO {

    private Long id;

    private Long documentId;

    private Integer versionNo;

    private Integer versionStatus;

    private String versionStatusName;

    private String titleSnapshot;

    private String contentText;

    private String contentHash;

    private Long sourceFileId;

    private Long sourceOcrJobId;

    private Integer chunkCount;

    private Integer tokenCount;

    private Long indexJobId;

    private LocalDateTime indexedTime;

    private LocalDateTime publishedTime;

    private String failReason;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}