package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiComplaintAnalysis;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AiComplaintAnalysisMapper extends BaseMapper<AiComplaintAnalysis> {

    @Update("""
        UPDATE ai_complaint_analysis
        SET analysis_status = 'PROCESSING', update_time = CURRENT_TIMESTAMP(3)
        WHERE id = #{analysisId} AND analysis_status = 'PENDING' AND deleted = 0
        """)
    int claimProcessing(@Param("analysisId") Long analysisId);

    /**
     * 释放终态遗留锁，或回收超过处理时限的活跃生成任务。
     */
    @Update("""
        UPDATE ai_complaint_analysis
        SET analysis_status = CASE
                WHEN analysis_status IN ('PENDING', 'PROCESSING') THEN 'FAILED'
                ELSE analysis_status
            END,
            active_generation_key = NULL,
            fail_reason = CASE
                WHEN analysis_status IN ('PENDING', 'PROCESSING') THEN 'AI analysis processing timeout'
                ELSE fail_reason
            END,
            update_user = #{actorId},
            update_time = CURRENT_TIMESTAMP(3)
        WHERE active_generation_key = #{activeGenerationKey}
          AND deleted = 0
          AND (
              analysis_status IN ('SUCCESS', 'FAILED')
              OR (
                  analysis_status IN ('PENDING', 'PROCESSING')
                  AND update_time < #{timeoutBefore}
              )
          )
        """)
    int releaseRecoverableGeneration(
            @Param("activeGenerationKey") String activeGenerationKey,
            @Param("timeoutBefore") LocalDateTime timeoutBefore,
            @Param("actorId") Long actorId);

    @Select("""
        SELECT * FROM ai_complaint_analysis
        WHERE complaint_id = #{complaintId}
          AND analysis_status = 'SUCCESS'
          AND deleted = 0
        ORDER BY version_no DESC, id DESC
        LIMIT 1
        """)
    AiComplaintAnalysis selectLatestSuccess(@Param("complaintId") Long complaintId);

    @Select("""
        SELECT COALESCE(MAX(version_no), 0)
        FROM ai_complaint_analysis
        WHERE complaint_id = #{complaintId} AND deleted = 0
        """)
    Integer selectMaxVersion(@Param("complaintId") Long complaintId);

    /**
     * 按分析 ID 查询并锁定记录。
     *
     * 主要用于反馈接口：
     * 即使反馈表中暂时没有记录，也可以通过锁定分析主记录，
     * 将同一分析的并发反馈请求串行化。
     */
    @Select("""
        SELECT *
        FROM ai_complaint_analysis
        WHERE id = #{analysisId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiComplaintAnalysis selectByIdForUpdate(
            @Param("analysisId")
            Long analysisId
    );
}
