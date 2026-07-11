package com.campus.runner.modules.ai.rag.embedding;

import java.util.List;

/**
 * P12 Embedding 向量生成接口。
 *
 * 业务层只依赖这个接口，不直接依赖 DeepSeek/OpenAI/Qwen。
 */
public interface EmbeddingProvider {

    /**
     * 生成单条文本向量。
     */
    List<Float> embed(String text);

    /**
     * 批量生成文本向量。
     */
    List<List<Float>> embedBatch(List<String> texts);

    /**
     * 当前 provider 名称。
     */
    String providerName();

    /**
     * 当前 embedding 模型名。
     */
    String model();

    /**
     * 向量维度。
     */
    int dimension();
}