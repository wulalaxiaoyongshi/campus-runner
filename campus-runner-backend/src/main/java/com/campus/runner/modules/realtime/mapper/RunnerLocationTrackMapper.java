package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationTrack;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 跑腿员位置轨迹 Mapper。
 */
@Mapper
public interface RunnerLocationTrackMapper
        extends BaseMapper<RunnerLocationTrack> {

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            order_id,
            order_no,
            runner_id,
            request_id,
            client_seq,
            longitude,
            latitude,
            accuracy,
            speed,
            direction,
            altitude,
            report_time,
            receive_time,
            abnormal_flag,
            abnormal_reason,
            source_type,
            raw_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_location_track
        WHERE order_id = #{orderId}
          AND runner_id = #{runnerId}
          AND abnormal_flag = 0
          AND deleted = 0
        ORDER BY report_time DESC, id DESC
        LIMIT 1
        """)
    RunnerLocationTrack selectLatestNormalPoint(
            @Param("orderId") Long orderId,
            @Param("runnerId") Long runnerId
    );

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            order_id,
            order_no,
            runner_id,
            request_id,
            client_seq,
            longitude,
            latitude,
            accuracy,
            speed,
            direction,
            altitude,
            report_time,
            receive_time,
            abnormal_flag,
            abnormal_reason,
            source_type,
            raw_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM runner_location_track
        WHERE runner_id = #{runnerId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    RunnerLocationTrack selectByRunnerRequestId(
            @Param("runnerId") Long runnerId,
            @Param("requestId") String requestId
    );
}