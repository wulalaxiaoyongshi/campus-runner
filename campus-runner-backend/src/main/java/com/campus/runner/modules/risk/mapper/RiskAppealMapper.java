package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskAppeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P09 风控申诉 Mapper。
 */
@Mapper
public interface RiskAppealMapper
        extends BaseMapper<RiskAppeal> {

    @Select("""
        SELECT *
        FROM risk_appeal
        WHERE id = #{appealId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskAppeal selectByIdForUpdate(
            @Param("appealId") Long appealId
    );

    @Select("""
        SELECT *
        FROM risk_appeal
        WHERE appeal_no = #{appealNo}
          AND deleted = 0
        LIMIT 1
        """)
    RiskAppeal selectByAppealNo(
            @Param("appealNo") String appealNo
    );

    @Select("""
        SELECT *
        FROM risk_appeal
        WHERE user_id = #{userId}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    RiskAppeal selectByUserRequestId(
            @Param("userId") Long userId,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT *
        FROM risk_appeal
        WHERE user_id = #{userId}
          AND risk_case_id = #{caseId}
          AND appeal_status IN (0, 1)
          AND deleted = 0
        LIMIT 1
        """)
    RiskAppeal selectProcessingByUserAndCase(
            @Param("userId") Long userId,
            @Param("caseId") Long caseId
    );
}