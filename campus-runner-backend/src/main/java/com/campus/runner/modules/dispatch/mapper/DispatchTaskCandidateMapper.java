package com.campus.runner.modules.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.dispatch.entity.DispatchTaskCandidate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 派单候选跑腿员 Mapper。
 */
@Mapper
public interface DispatchTaskCandidateMapper
        extends BaseMapper<DispatchTaskCandidate> {

    /**
     * 查询某个派单任务的候选人，按综合得分倒序。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_id,
            task_no,
            order_id,
            order_no,
            runner_id,
            runner_name,
            runner_phone,
            distance_meters,
            distance_score,
            rating_score,
            credit_score,
            activity_score,
            total_score,
            score_detail_json,
            candidate_status,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM dispatch_task_candidate
        WHERE task_id = #{taskId}
          AND deleted = 0
        ORDER BY total_score DESC, distance_meters ASC, id ASC
        """)
    List<DispatchTaskCandidate> selectByTaskIdOrderByScore(
            @Param("taskId") Long taskId
    );

    /**
     * 查询某个订单最近一次计算出的候选人。
     *
     * 第一版用于后台“计算订单候选跑腿员”接口展示。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_id,
            task_no,
            order_id,
            order_no,
            runner_id,
            runner_name,
            runner_phone,
            distance_meters,
            distance_score,
            rating_score,
            credit_score,
            activity_score,
            total_score,
            score_detail_json,
            candidate_status,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM dispatch_task_candidate
        WHERE order_id = #{orderId}
          AND deleted = 0
        ORDER BY create_time DESC, total_score DESC, distance_meters ASC, id ASC
        LIMIT #{limit}
        """)
    List<DispatchTaskCandidate> selectLatestByOrderId(
            @Param("orderId") Long orderId,
            @Param("limit") Integer limit
    );
}