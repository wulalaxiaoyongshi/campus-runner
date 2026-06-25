package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.CreditAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 信用账户 Mapper。
 */
@Mapper
public interface CreditAccountMapper extends BaseMapper<CreditAccount> {

    /**
     * 根据用户 ID 加锁查询信用账户。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            user_id,
            credit_score,
            level_code,
            total_review_count,
            positive_count,
            negative_count,
            appeal_count,
            appeal_success_count,
            manual_adjust_count,
            account_status,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_account
        WHERE user_id = #{userId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    CreditAccount selectByUserIdForUpdate(
            @Param("userId") Long userId
    );

    /**
     * 根据用户 ID 查询信用账户。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            user_id,
            credit_score,
            level_code,
            total_review_count,
            positive_count,
            negative_count,
            appeal_count,
            appeal_success_count,
            manual_adjust_count,
            account_status,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM credit_account
        WHERE user_id = #{userId}
          AND deleted = 0
        LIMIT 1
        """)
    CreditAccount selectByUserId(
            @Param("userId") Long userId
    );
}