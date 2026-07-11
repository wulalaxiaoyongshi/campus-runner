package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskDeviceContext;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/**
 * P09 设备上下文 Mapper。
 */
@Mapper
public interface RiskDeviceContextMapper
        extends BaseMapper<RiskDeviceContext> {

    @Select("""
        SELECT *
        FROM risk_device_context
        WHERE id = #{contextId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskDeviceContext selectByIdForUpdate(
            @Param("contextId") Long contextId
    );

    @Select("""
        SELECT *
        FROM risk_device_context
        WHERE user_id = #{userId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    RiskDeviceContext selectByUserRequestId(
            @Param("userId") Long userId,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT *
        FROM risk_device_context
        WHERE user_id = #{userId}
          AND deleted = 0
        ORDER BY report_time DESC, id DESC
        LIMIT 1
        """)
    RiskDeviceContext selectLatestByUserId(
            @Param("userId") Long userId
    );

    @Select("""
        SELECT COUNT(DISTINCT user_id)
        FROM risk_device_context
        WHERE device_fingerprint = #{deviceFingerprint}
          AND report_time >= #{beginTime}
          AND deleted = 0
        """)
    Long countDistinctUsersByDeviceFingerprint(
            @Param("deviceFingerprint") String deviceFingerprint,
            @Param("beginTime") LocalDateTime beginTime
    );
}