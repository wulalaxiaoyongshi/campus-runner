package com.campus.runner.modules.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.dispatch.entity.RunnerOrderRecommendation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 跑腿员订单推荐 Mapper。
 */
@Mapper
public interface RunnerOrderRecommendationMapper
        extends BaseMapper<RunnerOrderRecommendation> {

    /**
     * 根据推荐编号查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            recommendation_no,
            runner_id,
            order_id,
            order_no,
            recommend_score,
            distance_meters,
            reason_text,
            model_version,
            recommend_status,
            expire_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_order_recommendation
        WHERE recommendation_no = #{recommendationNo}
          AND deleted = 0
        LIMIT 1
        """)
    RunnerOrderRecommendation selectByRecommendationNo(
            @Param("recommendationNo") String recommendationNo
    );

    /**
     * 查询跑腿员某个订单的推荐记录。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            recommendation_no,
            runner_id,
            order_id,
            order_no,
            recommend_score,
            distance_meters,
            reason_text,
            model_version,
            recommend_status,
            expire_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_order_recommendation
        WHERE runner_id = #{runnerId}
          AND order_id = #{orderId}
          AND deleted = 0
        LIMIT 1
        """)
    RunnerOrderRecommendation selectByRunnerOrder(
            @Param("runnerId") Long runnerId,
            @Param("orderId") Long orderId
    );

    /**
     * 查询跑腿员有效推荐列表。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            recommendation_no,
            runner_id,
            order_id,
            order_no,
            recommend_score,
            distance_meters,
            reason_text,
            model_version,
            recommend_status,
            expire_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_order_recommendation
        WHERE runner_id = #{runnerId}
          AND recommend_status = #{recommendStatus}
          AND deleted = 0
          AND (expire_time IS NULL OR expire_time > #{now})
        ORDER BY recommend_score DESC, create_time DESC, id DESC
        LIMIT #{limit}
        """)
    List<RunnerOrderRecommendation> selectValidByRunner(
            @Param("runnerId") Long runnerId,
            @Param("recommendStatus") Integer recommendStatus,
            @Param("now") LocalDateTime now,
            @Param("limit") Integer limit
    );

    /**
     * 根据 ID 加锁查询。
     *
     * 使用场景：
     * 推荐反馈时更新推荐状态。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            recommendation_no,
            runner_id,
            order_id,
            order_no,
            recommend_score,
            distance_meters,
            reason_text,
            model_version,
            recommend_status,
            expire_time,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_order_recommendation
        WHERE id = #{id}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RunnerOrderRecommendation selectByIdForUpdate(
            @Param("id") Long id
    );

    /**
     * 查询某个订单对应的全部推荐记录。
     *
     * 用途：
     * 1. 订单被接走后，更新推荐状态。
     * 2. 订单取消/关闭后，让推荐记录过期。
     * 3. 清理相关跑腿员推荐缓存。
     */
    @Select("""
    SELECT
        id,
        school_id,
        campus_id,
        recommendation_no,
        runner_id,
        order_id,
        order_no,
        recommend_score,
        distance_meters,
        reason_text,
        model_version,
        recommend_status,
        expire_time,
        version,
        create_time,
        update_time,
        create_user,
        update_user,
        deleted
    FROM runner_order_recommendation
    WHERE order_id = #{orderId}
      AND deleted = 0
    """)
    List<RunnerOrderRecommendation> selectByOrderId(
            @Param("orderId") Long orderId
    );
}