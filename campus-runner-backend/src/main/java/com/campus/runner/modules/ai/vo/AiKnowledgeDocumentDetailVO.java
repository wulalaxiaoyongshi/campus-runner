package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识文档详情 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeDocumentDetailVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String documentNo;

    private String title;

    private String category;

    private String sourceType;

    private String sourceTypeName;

    private Long sourceFileId;

    private String sourceFileName;

    private Long sourceOcrJobId;

    private String contentType;

    private String contentTypeName;

    private Integer documentStatus;

    private String documentStatusName;

    private Long activeVersionId;

    private AiKnowledgeVersionVO activeVersion;

    private Long latestVersionId;

    private AiKnowledgeVersionVO latestVersion;

    private Integer chunkCount;

    private Integer tokenCount;

    private Long lastIndexJobId;

    private AiIndexJobVO lastIndexJob;

    private String scopeJson;

    private String tagsJson;

    private String remark;

    private Integer version;

    private LocalDateTime publishedTime;

    private LocalDateTime offlineTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}