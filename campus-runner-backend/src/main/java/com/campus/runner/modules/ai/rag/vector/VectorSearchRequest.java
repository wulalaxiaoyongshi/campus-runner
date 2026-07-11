package com.campus.runner.modules.ai.rag.vector;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * P12 向量检索请求。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VectorSearchRequest {

    private String collection;

    private List<Float> queryVector;

    private Integer topK;

    private BigDecimal minScore;

    /**
     * Qdrant filter JSON。
     *
     * 示例：
     * {
     *   "must": [
     *     {"key": "category", "match": {"value": "REFUND_RULE"}}
     *   ]
     * }
     */
    private String filterJson;
}