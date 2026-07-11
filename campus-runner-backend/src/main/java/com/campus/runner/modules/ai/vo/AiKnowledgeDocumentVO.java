package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识文档列表 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeDocumentVO {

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

    private Long latestVersionId;

    private Integer latestVersionNo;

    private Integer chunkCount;

    private Integer tokenCount;

    private Long lastIndexJobId;

    private String lastIndexJobStatusName;

    private LocalDateTime publishedTime;

    private LocalDateTime offlineTime;

    private String tagsJson;

    private String remark;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}