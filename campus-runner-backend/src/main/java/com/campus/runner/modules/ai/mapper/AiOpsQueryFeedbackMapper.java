package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiOpsQueryFeedback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AiOpsQueryFeedbackMapper
        extends BaseMapper<AiOpsQueryFeedback> {

    @Select("""
        SELECT *
        FROM ai_ops_query_feedback
        WHERE query_id = #{queryId}
          AND admin_id = #{adminId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiOpsQueryFeedback selectByQueryAndAdminForUpdate(
            @Param("queryId") Long queryId,
            @Param("adminId") Long adminId
    );
}
