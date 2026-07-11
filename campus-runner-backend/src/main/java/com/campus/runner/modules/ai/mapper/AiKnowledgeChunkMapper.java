package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiKnowledgeChunk;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P12 AI 知识切片 Mapper。
 */
@Mapper
public interface AiKnowledgeChunkMapper
        extends BaseMapper<AiKnowledgeChunk> {

    @Select("""
        SELECT *
        FROM ai_knowledge_chunk
        WHERE id = #{chunkId}
          AND deleted = 0
        LIMIT 1
        """)
    AiKnowledgeChunk selectByChunkId(
            @Param("chunkId") Long chunkId
    );

    @Select("""
        SELECT COUNT(1)
        FROM ai_knowledge_chunk
        WHERE document_id = #{documentId}
          AND version_id = #{versionId}
          AND deleted = 0
        """)
    Long countByDocumentAndVersion(
            @Param("documentId") Long documentId,
            @Param("versionId") Long versionId
    );

    @Select("""
        SELECT *
        FROM ai_knowledge_chunk
        WHERE vector_point_id = #{vectorPointId}
          AND deleted = 0
        LIMIT 1
        """)
    AiKnowledgeChunk selectByVectorPointId(
            @Param("vectorPointId") String vectorPointId
    );

    /**
     * 物理删除某个版本的切片。
     *
     * 说明：
     * 1. 切片属于可重建数据。
     * 2. 重新索引前清理旧切片更简单。
     * 3. 如果你想保留历史切片，可改成逻辑删除 UPDATE deleted = UNIX_TIMESTAMP()。
     */
    @Delete("""
        DELETE FROM ai_knowledge_chunk
        WHERE version_id = #{versionId}
        """)
    int deleteByVersionIdPhysically(
            @Param("versionId") Long versionId
    );
}