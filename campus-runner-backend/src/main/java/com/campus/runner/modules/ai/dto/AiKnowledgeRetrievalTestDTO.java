package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * P12 测试知识库召回效果 DTO。
 *
 * 对应接口：
 * POST /admin-api/v1/ai/knowledge/retrieval-test
 */
@Data
public class AiKnowledgeRetrievalTestDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 检索场景。
     *
     * 示例：
     * CUSTOMER_SERVICE
     * RAG_QA
     * COMPLAINT_ANALYSIS
     */
    @Size(max = 64, message = "scene长度不能超过64位")
    private String scene;

    @NotBlank(message = "查询内容不能为空")
    @Size(max = 1000, message = "查询内容长度不能超过1000位")
    private String queryText;

    @Min(value = 1, message = "topK最小为1")
    @Max(value = 20, message = "topK最大为20")
    private Integer topK = 5;

    @DecimalMin(value = "0.00", message = "minScore不能小于0")
    @DecimalMax(value = "1.00", message = "minScore不能大于1")
    private BigDecimal minScore;

    /**
     * 过滤条件 JSON。
     *
     * 示例：
     * {"category":"REFUND_RULE","documentStatus":2}
     */
    private String filtersJson;
}