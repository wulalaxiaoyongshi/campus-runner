package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P12 重新切片并建立向量索引 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ai/knowledge-documents/{documentId}/reindex
 */
@Data
public class AiKnowledgeDocumentReindexDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 指定版本ID。
     *
     * 不传时默认重建 latestVersionId。
     */
    private Long versionId;

    /**
     * 是否清理旧切片：
     * 0否，1是。
     *
     * 第一版建议传 1。
     */
    private Integer cleanOldChunks = 1;

    @Size(max = 512, message = "重建原因长度不能超过512位")
    private String reindexReason;

    @NotNull(message = "version不能为空")
    private Integer version;
}