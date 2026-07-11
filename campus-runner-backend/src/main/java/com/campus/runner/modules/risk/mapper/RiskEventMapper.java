package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P09 风险事件 Mapper。
 */
@Mapper
public interface RiskEventMapper
        extends BaseMapper<RiskEvent> {

    @Select("""
        SELECT *
        FROM risk_event
        WHERE id = #{eventId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskEvent selectByIdForUpdate(
            @Param("eventId") Long eventId
    );

    @Select("""
        SELECT *
        FROM risk_event
        WHERE event_no = #{eventNo}
          AND deleted = 0
        LIMIT 1
        """)
    RiskEvent selectByEventNo(
            @Param("eventNo") String eventNo
    );
}