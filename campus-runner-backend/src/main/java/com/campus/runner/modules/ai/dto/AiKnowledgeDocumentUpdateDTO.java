package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P12 修改知识文档并生成新版本 DTO。
 *
 * 对应接口：
 * PUT /admin-api/v1/ai/knowledge-documents/{documentId}
 *
 * 注意：
 * 1. 修改文档不是覆盖旧版本。
 * 2. 后端会新增一条 ai_knowledge_version。
 * 3. document.latestVersionId 指向新版本。
 * 4. 发布成功后 activeVersionId 才切到新版本。
 */
@Data
public class AiKnowledgeDocumentUpdateDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过200位")
    private String title;

    @NotBlank(message = "知识分类不能为空")
    @Size(max = 64, message = "知识分类长度不能超过64位")
    private String category;

    @NotBlank(message = "来源类型不能为空")
    @Size(max = 32, message = "来源类型长度不能超过32位")
    private String sourceType;

    private Long sourceFileId;

    private Long sourceOcrJobId;

    @NotBlank(message = "内容类型不能为空")
    @Size(max = 32, message = "内容类型长度不能超过32位")
    private String contentType;

    private String contentText;

    private String scopeJson;

    private String tagsJson;

    @Size(max = 512, message = "备注长度不能超过512位")
    private String remark;

    /**
     * 文档主表乐观锁版本号。
     */
    @NotNull(message = "version不能为空")
    private Integer version;
}