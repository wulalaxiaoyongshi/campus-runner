package com.campus.runner.modules.order.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

@Mapper
public interface OpsComplaintMetricReadMapper {

    @Select("""
        SELECT COUNT(1)
        FROM order_complaint
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    Long countComplaints(@Param("startTime") LocalDateTime startTime,
                         @Param("endTime") LocalDateTime endTime,
                         @Param("schoolId") Long schoolId,
                         @Param("campusId") Long campusId);
}
