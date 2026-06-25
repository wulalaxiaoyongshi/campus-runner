package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.CreditRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 信用规则 Mapper。
 */
@Mapper
public interface CreditRuleMapper extends BaseMapper<CreditRule> {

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
            scene,
            subject_role,
            min_rating,
            max_rating,
            change_score,
            daily_limit,
            rule_status,
            remark,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_rule
        WHERE rule_code = #{ruleCode}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    CreditRule selectByRuleCodeForUpdate(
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
            scene,
            subject_role,
            min_rating,
            max_rating,
            change_score,
            daily_limit,
            rule_status,
            remark,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_rule
        WHERE rule_code = #{ruleCode}
          AND rule_status = 1
          AND deleted = 0
        LIMIT 1
        """)
    CreditRule selectEnabledByRuleCode(
            @Param("ruleCode") String ruleCode
    );

    /**
     * 根据评分匹配订单评价规则。
     *
     * 规则示例：
     * REVIEW_POSITIVE：4-5分
     * REVIEW_NEUTRAL：3分
     * REVIEW_NEGATIVE：1-2分
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            rule_code,
            rule_name,
            scene,
            subject_role,
            min_rating,
            max_rating,
            change_score,
            daily_limit,
            rule_status,
            remark,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_rule
        WHERE scene = 'ORDER_REVIEW'
          AND rule_status = 1
          AND deleted = 0
          AND min_rating <= #{rating}
          AND max_rating >= #{rating}
        ORDER BY id ASC
        LIMIT 1
        """)
    CreditRule selectEnabledOrderReviewRuleByRating(
            @Param("rating") Integer rating
    );
}