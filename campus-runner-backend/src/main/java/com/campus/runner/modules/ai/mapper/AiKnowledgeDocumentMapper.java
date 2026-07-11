package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiKnowledgeDocument;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P12 AI 知识文档 Mapper。
 */
@Mapper
public interface AiKnowledgeDocumentMapper
        extends BaseMapper<AiKnowledgeDocument> {

    @Select("""
        SELECT *
        FROM ai_knowledge_document
        WHERE id = #{documentId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiKnowledgeDocument selectByIdForUpdate(
            @Param("documentId") Long documentId
    );

    @Select("""
        SELECT *
        FROM ai_knowledge_document
        WHERE document_no = #{documentNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiKnowledgeDocument selectByDocumentNo(
            @Param("documentNo") String documentNo
    );

    @Select("""
        SELECT *
        FROM ai_knowledge_document
        WHERE document_no = #{documentNo}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiKnowledgeDocument selectByDocumentNoForUpdate(
            @Param("documentNo") String documentNo
    );
}