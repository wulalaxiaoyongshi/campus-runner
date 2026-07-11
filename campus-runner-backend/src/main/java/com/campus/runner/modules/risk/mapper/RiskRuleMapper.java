package com.campus.runner.modules.risk.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.risk.entity.RiskRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * P09 风控规则 Mapper。
 */
@Mapper
public interface RiskRuleMapper
        extends BaseMapper<RiskRule> {

    @Select("""
        SELECT *
        FROM risk_rule
        WHERE id = #{ruleId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RiskRule selectByIdForUpdate(
            @Param("ruleId") Long ruleId
    );

    @Select("""
        SELECT *
        FROM risk_rule
        WHERE rule_code = #{ruleCode}
          AND deleted = 0
        LIMIT 1
        """)
    RiskRule selectByRuleCode(
            @Param("ruleCode") String ruleCode
    );

    @Select("""
        SELECT *
        FROM risk_rule
        WHERE school_id = #{schoolId}
          AND campus_id = #{campusId}
          AND rule_status = 1
          AND deleted = 0
        ORDER BY risk_level DESC, risk_score DESC, id ASC
        """)
    List<RiskRule> selectActiveRules(
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId
    );

    @Select("""
        SELECT *
        FROM risk_rule
        WHERE school_id = #{schoolId}
          AND campus_id = #{campusId}
          AND trigger_event_type = #{triggerEventType}
          AND rule_status = 1
          AND deleted = 0
        ORDER BY risk_level DESC, risk_score DESC, id ASC
        """)
    List<RiskRule> selectActiveRulesByTriggerEventType(
            @Param("schoolId") Long schoolId,
            @Param("campusId") Long campusId,
            @Param("triggerEventType") String triggerEventType
    );
}