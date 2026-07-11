package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiIndexJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P12 AI 知识库索引任务 Mapper。
 */
@Mapper
public interface AiIndexJobMapper
        extends BaseMapper<AiIndexJob> {

    @Select("""
        SELECT *
        FROM ai_index_job
        WHERE id = #{jobId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiIndexJob selectByIdForUpdate(
            @Param("jobId") Long jobId
    );

    @Select("""
        SELECT *
        FROM ai_index_job
        WHERE job_no = #{jobNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiIndexJob selectByJobNo(
            @Param("jobNo") String jobNo
    );

    @Select("""
        SELECT *
        FROM ai_index_job
        WHERE job_no = #{jobNo}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiIndexJob selectByJobNoForUpdate(
            @Param("jobNo") String jobNo
    );

    @Select("""
        SELECT *
        FROM ai_index_job
        WHERE document_id = #{documentId}
          AND version_id = #{versionId}
          AND job_type = #{jobType}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    AiIndexJob selectByRequest(
            @Param("documentId") Long documentId,
            @Param("versionId") Long versionId,
            @Param("jobType") String jobType,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT *
        FROM ai_index_job
        WHERE document_id = #{documentId}
          AND deleted = 0
        ORDER BY id DESC
        LIMIT 1
        """)
    AiIndexJob selectLatestByDocumentId(
            @Param("documentId") Long documentId
    );
}