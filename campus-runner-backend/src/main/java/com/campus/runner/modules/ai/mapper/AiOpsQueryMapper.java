package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface AiOpsQueryMapper extends BaseMapper<AiOpsQuery> {

    @Select("""
        SELECT *
        FROM ai_ops_query
        WHERE id = #{queryId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiOpsQuery selectByIdForUpdate(
            @Param("queryId") Long queryId
    );

    @Select("""
        SELECT *
        FROM ai_ops_query
        WHERE admin_id = #{adminId}
          AND session_id = #{sessionId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    AiOpsQuery selectByAdminSessionRequest(
            @Param("adminId") Long adminId,
            @Param("sessionId") Long sessionId,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT *
        FROM ai_ops_query
        WHERE admin_id = #{adminId}
          AND session_id = #{sessionId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiOpsQuery selectByAdminSessionRequestForUpdate(
            @Param("adminId") Long adminId,
            @Param("sessionId") Long sessionId,
            @Param("requestId") String requestId
    );

    @Update("""
        UPDATE ai_ops_query
        SET processing_token = #{processingToken},
            processing_expire_time = #{processingExpireTime},
            trace_id = #{traceId},
            stream_mode = #{streamMode},
            update_user = #{adminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{queryId}
          AND admin_id = #{adminId}
          AND status = 'PROCESSING'
          AND deleted = 0
          AND version = #{version}
          AND (
              processing_token IS NULL
              OR processing_expire_time IS NULL
              OR processing_expire_time <= #{now}
          )
        """)
    int claimProcessing(
            @Param("queryId") Long queryId,
            @Param("adminId") Long adminId,
            @Param("version") Integer version,
            @Param("processingToken") String processingToken,
            @Param("processingExpireTime") LocalDateTime processingExpireTime,
            @Param("traceId") String traceId,
            @Param("streamMode") Integer streamMode,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_query
        SET status = 'PROCESSING',
            answer = NULL,
            answer_preview = NULL,
            plan_json = NULL,
            metrics_json = NULL,
            filters_json = NULL,
            chart_spec_json = NULL,
            series_json = NULL,
            data_as_of = NULL,
            confidence = NULL,
            limitations_json = NULL,
            tool_calls_json = NULL,
            model_profile_code = NULL,
            model_name = NULL,
            prompt_version = NULL,
            input_tokens = NULL,
            output_tokens = NULL,
            latency_ms = NULL,
            error_code = NULL,
            error_message = NULL,
            stream_mode = #{streamMode},
            processing_token = #{processingToken},
            processing_expire_time = #{processingExpireTime},
            trace_id = #{traceId},
            update_user = #{adminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{queryId}
          AND admin_id = #{adminId}
          AND status IN ('FAILED', 'BLOCKED')
          AND version = #{version}
          AND deleted = 0
        """)
    int restartForRetry(
            @Param("queryId") Long queryId,
            @Param("adminId") Long adminId,
            @Param("version") Integer version,
            @Param("processingToken") String processingToken,
            @Param("processingExpireTime") LocalDateTime processingExpireTime,
            @Param("traceId") String traceId,
            @Param("streamMode") Integer streamMode,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_query
        SET status = 'SUCCESS',
            answer = #{answer},
            answer_preview = #{answerPreview},
            plan_json = #{planJson},
            metrics_json = #{metricsJson},
            filters_json = #{filtersJson},
            chart_spec_json = #{chartSpecJson},
            series_json = #{seriesJson},
            data_as_of = #{dataAsOf},
            confidence = #{confidence},
            limitations_json = #{limitationsJson},
            tool_calls_json = #{toolCallsJson},
            model_profile_code = #{modelProfileCode},
            model_name = #{modelName},
            prompt_version = #{promptVersion},
            input_tokens = #{inputTokens},
            output_tokens = #{outputTokens},
            latency_ms = #{latencyMs},
            error_code = NULL,
            error_message = NULL,
            processing_token = NULL,
            processing_expire_time = NULL,
            update_user = #{adminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{queryId}
          AND admin_id = #{adminId}
          AND status = 'PROCESSING'
          AND processing_token = #{processingToken}
          AND deleted = 0
        """)
    int markSuccess(
            @Param("queryId") Long queryId,
            @Param("adminId") Long adminId,
            @Param("processingToken") String processingToken,
            @Param("answer") String answer,
            @Param("answerPreview") String answerPreview,
            @Param("planJson") String planJson,
            @Param("metricsJson") String metricsJson,
            @Param("filtersJson") String filtersJson,
            @Param("chartSpecJson") String chartSpecJson,
            @Param("seriesJson") String seriesJson,
            @Param("dataAsOf") LocalDateTime dataAsOf,
            @Param("confidence") BigDecimal confidence,
            @Param("limitationsJson") String limitationsJson,
            @Param("toolCallsJson") String toolCallsJson,
            @Param("modelProfileCode") String modelProfileCode,
            @Param("modelName") String modelName,
            @Param("promptVersion") Integer promptVersion,
            @Param("inputTokens") Integer inputTokens,
            @Param("outputTokens") Integer outputTokens,
            @Param("latencyMs") Long latencyMs,
            @Param("now") LocalDateTime now
    );

    @Update("""
        UPDATE ai_ops_query
        SET status = #{targetStatus},
            error_code = #{errorCode},
            error_message = #{errorMessage},
            latency_ms = #{latencyMs},
            processing_token = NULL,
            processing_expire_time = NULL,
            update_user = #{adminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{queryId}
          AND admin_id = #{adminId}
          AND status = 'PROCESSING'
          AND processing_token = #{processingToken}
          AND deleted = 0
        """)
    int markFailedOrBlocked(
            @Param("queryId") Long queryId,
            @Param("adminId") Long adminId,
            @Param("processingToken") String processingToken,
            @Param("targetStatus") String targetStatus,
            @Param("errorCode") String errorCode,
            @Param("errorMessage") String errorMessage,
            @Param("latencyMs") Long latencyMs,
            @Param("now") LocalDateTime now
    );
}
