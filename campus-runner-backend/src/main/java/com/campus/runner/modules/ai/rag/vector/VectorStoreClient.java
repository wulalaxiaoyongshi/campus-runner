package com.campus.runner.modules.ai.rag.vector;

import java.util.List;

/**
 * P12 向量数据库客户端接口。
 *
 * 业务层只依赖这个接口，不直接依赖 Qdrant。
 */
public interface VectorStoreClient {

    /**
     * 确保 collection 存在。
     */
    void ensureCollection(
            String collection,
            int vectorSize
    );

    /**
     * 批量写入向量点。
     */
    void upsertPoints(
            String collection,
            List<VectorPoint> points
    );

    /**
     * 向量搜索。
     */
    List<VectorSearchResult> search(
            VectorSearchRequest request
    );

    /**
     * 删除指定 point。
     */
    void deletePoints(
            String collection,
            List<String> pointIds
    );

    /**
     * provider 名称。
     */
    String providerName();
}