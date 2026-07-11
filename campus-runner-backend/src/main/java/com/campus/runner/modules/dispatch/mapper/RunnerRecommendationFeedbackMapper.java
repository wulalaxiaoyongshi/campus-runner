package com.campus.runner.modules.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.dispatch.entity.RunnerRecommendationFeedback;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 推荐反馈 Mapper。
 */
@Mapper
public interface RunnerRecommendationFeedbackMapper
        extends BaseMapper<RunnerRecommendationFeedback> {

    /**
     * 根据跑腿员和 requestId 查询反馈。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            feedback_no,
            request_id,
            recommendation_id,
            recommendation_no,
            runner_id,
            order_id,
            order_no,
            feedback_type,
            feedback_remark,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_recommendation_feedback
        WHERE runner_id = #{runnerId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    RunnerRecommendationFeedback selectByRunnerRequestId(
            @Param("runnerId") Long runnerId,
            @Param("requestId") String requestId
    );



}