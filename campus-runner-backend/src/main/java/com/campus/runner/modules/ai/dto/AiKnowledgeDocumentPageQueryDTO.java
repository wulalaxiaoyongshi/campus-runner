package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * P12 分页查询知识文档 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/ai/knowledge-documents
 */
@Data
public class AiKnowledgeDocumentPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    /**
     * 文档编号。
     */
    private String documentNo;

    /**
     * 标题模糊查询。
     */
    private String title;

    /**
     * 知识分类。
     *
     * 示例：
     * CUSTOMER_SERVICE
     * REFUND_RULE
     * COMPLAINT_RULE
     * RUNNER_RULE
     */
    private String category;

    /**
     * 来源类型：MANUAL / FILE / OCR。
     */
    private String sourceType;

    /**
     * 内容类型：PLAIN_TEXT / MARKDOWN / TXT / PDF / WORD / OCR_TEXT。
     */
    private String contentType;

    /**
     * 文档状态：
     * 0草稿，1索引中，2已发布，3已下线，4索引失败。
     */
    private Integer documentStatus;

    private Long sourceFileId;

    private Long sourceOcrJobId;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}