package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * P12 新增知识文档草稿 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ai/knowledge-documents
 *
 * 说明：
 * 1. sourceType = MANUAL 时，contentText 必填。
 * 2. sourceType = FILE 时，sourceFileId 必填。
 * 3. sourceType = OCR 时，sourceOcrJobId 必填。
 * 4. 第一版建议优先支持 MANUAL 和 FILE。
 */
@Data
public class AiKnowledgeDocumentCreateDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题长度不能超过200位")
    private String title;

    @NotBlank(message = "知识分类不能为空")
    @Size(max = 64, message = "知识分类长度不能超过64位")
    private String category;

    /**
     * 来源类型：MANUAL / FILE / OCR。
     */
    @NotBlank(message = "来源类型不能为空")
    @Size(max = 32, message = "来源类型长度不能超过32位")
    private String sourceType;

    /**
     * 来源文件ID。
     */
    private Long sourceFileId;

    /**
     * 来源 OCR 任务ID。
     */
    private Long sourceOcrJobId;

    /**
     * 内容类型：
     * PLAIN_TEXT / MARKDOWN / TXT / PDF / WORD / OCR_TEXT。
     */
    @NotBlank(message = "内容类型不能为空")
    @Size(max = 32, message = "内容类型长度不能超过32位")
    private String contentType;

    /**
     * 文档正文。
     *
     * MANUAL 时必填。
     * FILE/OCR 时可由后端从文件或 OCR 结果解析。
     */
    private String contentText;

    /**
     * 适用范围 JSON。
     *
     * 示例：
     * {"scenes":["CUSTOMER_SERVICE"],"clientTypes":["APP","ADMIN"]}
     */
    private String scopeJson;

    /**
     * 标签 JSON。
     *
     * 示例：
     * ["退款","取消订单","客服"]
     */
    private String tagsJson;

    @Size(max = 512, message = "备注长度不能超过512位")
    private String remark;
}