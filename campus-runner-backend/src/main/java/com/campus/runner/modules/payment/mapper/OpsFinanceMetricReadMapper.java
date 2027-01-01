package com.campus.runner.modules.payment.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface OpsFinanceMetricReadMapper {

    @Select("""
        SELECT COALESCE(SUM(income_amount), 0)
        FROM platform_income_record
        WHERE deleted = 0
          AND income_status = 1
          AND income_time >= #{startTime}
          AND income_time < #{endTime}
          AND school_id = #{schoolId}
          AND campus_id = #{campusId}
        """)
    BigDecimal sumBookedPlatformIncome(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId);
}
