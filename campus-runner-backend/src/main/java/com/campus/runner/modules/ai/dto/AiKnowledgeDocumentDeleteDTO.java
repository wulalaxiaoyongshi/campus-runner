package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P12 删除未发布知识文档 DTO。
 *
 * 对应接口：
 * DELETE /admin-api/v1/ai/knowledge-documents/{documentId}
 */
@Data
public class AiKnowledgeDocumentDeleteDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 512, message = "删除原因长度不能超过512位")
    private String deleteReason;

    @NotNull(message = "version不能为空")
    private Integer version;
}