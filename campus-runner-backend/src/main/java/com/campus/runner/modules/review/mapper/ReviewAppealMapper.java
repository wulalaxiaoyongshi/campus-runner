package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.ReviewAppeal;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 评价申诉 Mapper。
 */
@Mapper
public interface ReviewAppealMapper extends BaseMapper<ReviewAppeal> {

    /**
     * 根据申诉 ID 加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            appeal_no,
            active_key,
            review_id,
            order_id,
            order_no,
            appellant_id,
            appellant_role,
            reason_type,
            reason,
            appeal_status,
            decision,
            handle_result,
            credit_correction,
            handler_admin_id,
            handle_time,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM review_appeal
        WHERE id = #{appealId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    ReviewAppeal selectByIdForUpdate(
            @Param("appealId") Long appealId
    );

    /**
     * 根据 activeKey 加锁查询。
     *
     * 未结束申诉 activeKey = REVIEW:{reviewId}
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            appeal_no,
            active_key,
            review_id,
            order_id,
            order_no,
            appellant_id,
            appellant_role,
            reason_type,
            reason,
            appeal_status,
            decision,
            handle_result,
            credit_correction,
            handler_admin_id,
            handle_time,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM review_appeal
        WHERE active_key = #{activeKey}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    ReviewAppeal selectByActiveKeyForUpdate(
            @Param("activeKey") String activeKey
    );

    /**
     * 根据评价 ID 查询未结束申诉。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            appeal_no,
            active_key,
            review_id,
            order_id,
            order_no,
            appellant_id,
            appellant_role,
            reason_type,
            reason,
            appeal_status,
            decision,
            handle_result,
            credit_correction,
            handler_admin_id,
            handle_time,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM review_appeal
        WHERE review_id = #{reviewId}
          AND appeal_status IN (0, 1)
          AND deleted = 0
        ORDER BY id DESC
        LIMIT 1
        """)
    ReviewAppeal selectProcessingByReviewId(
            @Param("reviewId") Long reviewId
    );
}