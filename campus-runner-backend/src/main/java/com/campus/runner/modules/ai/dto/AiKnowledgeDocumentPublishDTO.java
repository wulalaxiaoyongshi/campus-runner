package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P12 发布知识文档 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ai/knowledge-documents/{documentId}/publish
 *
 * 说明：
 * 1. 发布会创建 ai_index_job。
 * 2. 通过 outbox_event + MQ 异步切片、Embedding、写向量库。
 * 3. 索引成功后才真正切换 activeVersionId。
 */
@Data
public class AiKnowledgeDocumentPublishDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 指定要发布的版本ID。
     *
     * 不传时默认发布 latestVersionId。
     */
    private Long versionId;

    /**
     * 是否强制重新索引：
     * 0否，1是。
     */
    private Integer forceReindex = 0;

    @Size(max = 512, message = "发布备注长度不能超过512位")
    private String publishRemark;

    @NotNull(message = "version不能为空")
    private Integer version;
}