package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskCase;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P09 风控案件 Mapper。
 */
@Mapper
public interface RiskCaseMapper
        extends BaseMapper<RiskCase> {

    @Select("""
        SELECT *
        FROM risk_case
        WHERE id = #{caseId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskCase selectByIdForUpdate(
            @Param("caseId") Long caseId
    );

    @Select("""
        SELECT *
        FROM risk_case
        WHERE case_no = #{caseNo}
          AND deleted = 0
        LIMIT 1
        """)
    RiskCase selectByCaseNo(
            @Param("caseNo") String caseNo
    );

    @Select("""
        SELECT *
        FROM risk_case
        WHERE source_event_id = #{eventId}
          AND deleted = 0
        LIMIT 1
        """)
    RiskCase selectBySourceEventId(
            @Param("eventId") Long eventId
    );
}