package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 跑腿员最新位置 Mapper。
 */
@Mapper
public interface RunnerLocationLatestMapper
        extends BaseMapper<RunnerLocationLatest> {

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            order_id,
            order_no,
            runner_id,
            longitude,
            latitude,
            accuracy,
            speed,
            direction,
            altitude,
            report_time,
            track_id,
            source_type,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_location_latest
        WHERE order_id = #{orderId}
          AND deleted = 0
        LIMIT 1
        """)
    RunnerLocationLatest selectByOrderId(
            @Param("orderId") Long orderId
    );

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            order_id,
            order_no,
            runner_id,
            longitude,
            latitude,
            accuracy,
            speed,
            direction,
            altitude,
            report_time,
            track_id,
            source_type,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_location_latest
        WHERE order_id = #{orderId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RunnerLocationLatest selectByOrderIdForUpdate(
            @Param("orderId") Long orderId
    );

    /**
     * 查询跑腿员最近一次有效位置。
     *
     * 注意：
     * 当前 runner_location_latest 是订单维度最新位置表，
     * 但通过 runner_id + report_time 索引，
     * 可以拿到该跑腿员最近一次配送位置。
     *
     * 用途：
     * P08 智能派单候选人距离评分。
     */
    @Select("""
    SELECT
        id,
        school_id,
        campus_id,
        order_id,
        order_no,
        runner_id,
        longitude,
        latitude,
        accuracy,
        speed,
        direction,
        altitude,
        report_time,
        track_id,
        source_type,
        version,
        create_time,
        update_time,
        create_user,
        update_user,
        deleted
    FROM runner_location_latest
    WHERE runner_id = #{runnerId}
      AND deleted = 0
    ORDER BY report_time DESC, id DESC
    LIMIT 1
    """)
    RunnerLocationLatest selectLatestByRunnerId(
            @Param("runnerId") Long runnerId
    );
}