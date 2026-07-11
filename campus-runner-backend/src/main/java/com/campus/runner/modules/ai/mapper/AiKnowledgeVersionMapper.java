package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiKnowledgeVersion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P12 AI 知识文档版本 Mapper。
 */
@Mapper
public interface AiKnowledgeVersionMapper
        extends BaseMapper<AiKnowledgeVersion> {

    @Select("""
        SELECT *
        FROM ai_knowledge_version
        WHERE id = #{versionId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiKnowledgeVersion selectByIdForUpdate(
            @Param("versionId") Long versionId
    );

    @Select("""
        SELECT *
        FROM ai_knowledge_version
        WHERE document_id = #{documentId}
          AND version_no = #{versionNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiKnowledgeVersion selectByDocumentIdAndVersionNo(
            @Param("documentId") Long documentId,
            @Param("versionNo") Integer versionNo
    );

    @Select("""
        SELECT *
        FROM ai_knowledge_version
        WHERE document_id = #{documentId}
          AND deleted = 0
        ORDER BY version_no DESC, id DESC
        LIMIT 1
        """)
    AiKnowledgeVersion selectLatestByDocumentId(
            @Param("documentId") Long documentId
    );

    @Select("""
        SELECT COALESCE(MAX(version_no), 0)
        FROM ai_knowledge_version
        WHERE document_id = #{documentId}
          AND deleted = 0
        """)
    Integer selectMaxVersionNo(
            @Param("documentId") Long documentId
    );
}