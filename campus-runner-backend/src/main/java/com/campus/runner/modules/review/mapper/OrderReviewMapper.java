package com.campus.runner.modules.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.review.entity.OrderReview;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单评价 Mapper。
 */
@Mapper
public interface OrderReviewMapper extends BaseMapper<OrderReview> {

    /**
     * 根据评价 ID 加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            review_no,
            order_id,
            order_no,
            reviewer_id,
            reviewer_role,
            reviewee_id,
            reviewee_role,
            rating,
            content,
            tags_json,
            anonymous_flag,
            visibility,
            review_status,
            credit_impact,
            editable_until,
            appeal_deadline,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_review
        WHERE id = #{reviewId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderReview selectByIdForUpdate(
            @Param("reviewId") Long reviewId
    );

    /**
     * 根据订单 ID + 评价人角色加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            review_no,
            order_id,
            order_no,
            reviewer_id,
            reviewer_role,
            reviewee_id,
            reviewee_role,
            rating,
            content,
            tags_json,
            anonymous_flag,
            visibility,
            review_status,
            credit_impact,
            editable_until,
            appeal_deadline,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_review
        WHERE order_id = #{orderId}
          AND reviewer_role = #{reviewerRole}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderReview selectByOrderIdAndReviewerRoleForUpdate(
            @Param("orderId") Long orderId,
            @Param("reviewerRole") Integer reviewerRole
    );

    /**
     * 根据订单 ID + 评价人角色查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            review_no,
            order_id,
            order_no,
            reviewer_id,
            reviewer_role,
            reviewee_id,
            reviewee_role,
            rating,
            content,
            tags_json,
            anonymous_flag,
            visibility,
            review_status,
            credit_impact,
            editable_until,
            appeal_deadline,
            version,
            request_id,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_review
        WHERE order_id = #{orderId}
          AND reviewer_role = #{reviewerRole}
          AND deleted = 0
        LIMIT 1
        """)
    OrderReview selectByOrderIdAndReviewerRole(
            @Param("orderId") Long orderId,
            @Param("reviewerRole") Integer reviewerRole
    );
}