package com.campus.runner.modules.ai.rag.vector;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * P12 向量点。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VectorPoint {

    /**
     * Qdrant point id。
     */
    private String pointId;

    /**
     * 向量。
     */
    private List<Float> vector;

    /**
     * Qdrant payload。
     */
    private Map<String, Object> payload;
}