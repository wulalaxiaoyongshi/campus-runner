package com.campus.runner.modules.order.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface OpsOrderMetricReadMapper {

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    Long countCreatedOrders(@Param("startTime") LocalDateTime startTime,
                            @Param("endTime") LocalDateTime endTime,
                            @Param("schoolId") Long schoolId,
                            @Param("campusId") Long campusId);

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND complete_time >= #{startTime}
          AND complete_time < #{endTime}
          AND order_status = 6
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    Long countCompletedOrders(@Param("startTime") LocalDateTime startTime,
                              @Param("endTime") LocalDateTime endTime,
                              @Param("schoolId") Long schoolId,
                              @Param("campusId") Long campusId);

    @Select("""
        SELECT COUNT(1)
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND order_status = 7
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    Long countCanceledOrdersFromCreatedCohort(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId);

    @Select("""
        SELECT AVG(TIMESTAMPDIFF(SECOND, create_time, accept_time))
        FROM campus_order
        WHERE deleted = 0
          AND create_time >= #{startTime}
          AND create_time < #{endTime}
          AND accept_time IS NOT NULL
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    BigDecimal averageAcceptSeconds(@Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime,
                                    @Param("schoolId") Long schoolId,
                                    @Param("campusId") Long campusId);
}
