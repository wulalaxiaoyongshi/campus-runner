package com.campus.runner.modules.ai.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface OpsMetricMapper {

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    Long countCreatedOrders(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND complete_time >= #{startTime}
          AND complete_time < #{endTime}
          AND order_status = 6
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    Long countCompletedOrders(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND order_status = 7
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    Long countCanceledOrders(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT AVG(TIMESTAMPDIFF(SECOND, create_time, accept_time))
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND accept_time IS NOT NULL
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    BigDecimal avgAcceptSeconds(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT COALESCE(SUM(income_amount), 0)
        FROM platform_income_record
        WHERE deleted = 0
          AND income_status = 1
          AND income_time >= #{startTime}
          AND income_time < #{endTime}
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    BigDecimal sumPlatformIncome(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT COUNT(1)
        FROM order_complaint
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND (#{schoolId} IS NULL OR school_id = #{schoolId})
          AND (#{campusId} IS NULL OR campus_id = #{campusId})
        """)
    Long countComplaints(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );
}
