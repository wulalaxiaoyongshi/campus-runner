package com.campus.runner.modules.timeout.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.timeout.entity.OrderTimeoutRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单超时规则 Mapper。
 */
@Mapper
public interface OrderTimeoutRuleMapper
        extends BaseMapper<OrderTimeoutRule> {

    /**
     * 根据规则编码加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            rule_code,
            rule_name,
            trigger_order_status,
            trigger_pay_status,
            trigger_fund_status,
            timeout_minutes,
            timeout_action,
            rule_status,
            mq_topic,
            mq_tag,
            max_retry_count,
            remark,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_timeout_rule
        WHERE rule_code = #{ruleCode}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderTimeoutRule selectByRuleCodeForUpdate(
            @Param("ruleCode") String ruleCode
    );

    /**
     * 查询启用规则。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            rule_code,
            rule_name,
            trigger_order_status,
            trigger_pay_status,
            trigger_fund_status,
            timeout_minutes,
            timeout_action,
            rule_status,
            mq_topic,
            mq_tag,
            max_retry_count,
            remark,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_timeout_rule
        WHERE rule_code = #{ruleCode}
          AND rule_status = 1
          AND deleted = 0
        LIMIT 1
        """)
    OrderTimeoutRule selectEnabledByRuleCode(
            @Param("ruleCode") String ruleCode
    );
}