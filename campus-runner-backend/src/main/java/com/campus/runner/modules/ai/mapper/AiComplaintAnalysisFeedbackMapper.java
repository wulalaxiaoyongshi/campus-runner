package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiComplaintAnalysisFeedback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiComplaintAnalysisFeedbackMapper extends BaseMapper<AiComplaintAnalysisFeedback> {

    @Select("""
        SELECT * FROM ai_complaint_analysis_feedback
        WHERE analysis_id = #{analysisId} AND admin_id = #{adminId} AND deleted = 0
        LIMIT 1 FOR UPDATE
        """)
    AiComplaintAnalysisFeedback selectForUpdate(
            @Param("analysisId") Long analysisId,
            @Param("adminId") Long adminId);
}
