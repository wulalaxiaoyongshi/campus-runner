package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiOpsExportJob;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface AiOpsExportJobMapper
        extends BaseMapper<AiOpsExportJob> {

    @Select("""
        SELECT *
        FROM ai_ops_export_job
        WHERE id = #{jobId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiOpsExportJob selectByIdForUpdate(
            @Param("jobId") Long jobId
    );

    @Select("""
        SELECT *
        FROM ai_ops_export_job
        WHERE admin_id = #{adminId}
          AND query_id = #{queryId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    AiOpsExportJob selectByAdminQueryRequest(
            @Param("adminId") Long adminId,
            @Param("queryId") Long queryId,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT id
        FROM ai_ops_export_job
        WHERE deleted = 0
          AND retry_count < max_retry_count
          AND (
              (
                job_status IN ('PENDING', 'FAILED')
                AND (
                    next_retry_time IS NULL
                    OR next_retry_time <= #{now}
                )
              )
              OR
              (
                job_status = 'PROCESSING'
                AND processing_expire_time IS NOT NULL
                AND processing_expire_time <= #{now}
              )
          )
        ORDER BY create_time ASC, id ASC
        LIMIT #{limit}
        """)
    List<Long> selectDueJobIds(
            @Param("now") LocalDateTime now,
            @Param("limit") int limit
    );

    @Update("""
        UPDATE ai_ops_export_job
        SET job_status = 'PROCESSING',
            progress = 5,
            processing_token = #{processingToken},
            processing_expire_time = #{processingExpireTime},
            start_time = #{now},
            next_retry_time = NULL,
            error_code = NULL,
            error_message = NULL,
            update_time = #{now},
            update_user = #{operatorId},
            version = version + 1
        WHERE id = #{jobId}
          AND deleted = 0
          AND retry_count < max_retry_count
          AND (
              (
                job_status IN ('PENDING', 'FAILED')
                AND (
                    next_retry_time IS NULL
                    OR next_retry_time <= #{now}
                )
              )
              OR
              (
                job_status = 'PROCESSING'
                AND processing_expire_time IS NOT NULL
                AND processing_expire_time <= #{now}
              )
          )
        """)
    int claim(
            @Param("jobId") Long jobId,
            @Param("processingToken") String processingToken,
            @Param("processingExpireTime")
            LocalDateTime processingExpireTime,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_export_job
        SET progress = #{progress},
            update_time = #{now},
            update_user = #{operatorId},
            version = version + 1
        WHERE id = #{jobId}
          AND job_status = 'PROCESSING'
          AND processing_token = #{processingToken}
          AND deleted = 0
        """)
    int updateProgress(
            @Param("jobId") Long jobId,
            @Param("processingToken") String processingToken,
            @Param("progress") Integer progress,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_export_job
        SET job_status = 'SUCCESS',
            progress = 100,
            file_id = #{fileId},
            processing_token = NULL,
            processing_expire_time = NULL,
            next_retry_time = NULL,
            error_code = NULL,
            error_message = NULL,
            finish_time = #{now},
            update_time = #{now},
            update_user = #{operatorId},
            version = version + 1
        WHERE id = #{jobId}
          AND job_status = 'PROCESSING'
          AND processing_token = #{processingToken}
          AND deleted = 0
        """)
    int markSuccess(
            @Param("jobId") Long jobId,
            @Param("processingToken") String processingToken,
            @Param("fileId") Long fileId,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_export_job
        SET job_status = 'FAILED',
            retry_count = retry_count + 1,
            next_retry_time = CASE
                WHEN retry_count + 1 >= max_retry_count
                    THEN NULL
                ELSE #{nextRetryTime}
            END,
            processing_token = NULL,
            processing_expire_time = NULL,
            error_code = #{errorCode},
            error_message = #{errorMessage},
            finish_time = CASE
                WHEN retry_count + 1 >= max_retry_count
                    THEN #{now}
                ELSE NULL
            END,
            update_time = #{now},
            update_user = #{operatorId},
            version = version + 1
        WHERE id = #{jobId}
          AND job_status = 'PROCESSING'
          AND processing_token = #{processingToken}
          AND deleted = 0
        """)
    int markFailed(
            @Param("jobId") Long jobId,
            @Param("processingToken") String processingToken,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("nextRetryTime") LocalDateTime nextRetryTime,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_export_job
        SET outbox_event_id = #{outboxEventId},
            update_time = #{now},
            update_user = #{operatorId},
            version = version + 1
        WHERE id = #{jobId}
          AND outbox_event_id IS NULL
          AND deleted = 0
        """)
    int bindOutboxEvent(
            @Param("jobId") Long jobId,
            @Param("outboxEventId") Long outboxEventId,
            @Param("operatorId") Long operatorId,
            @Param("now") LocalDateTime now
    );
}
