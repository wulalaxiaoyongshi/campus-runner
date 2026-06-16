package com.campus.runner.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.order.entity.OrderComplaint;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单投诉 Mapper。
 */
@Mapper
public interface OrderComplaintMapper
        extends BaseMapper<OrderComplaint> {

    /**
     * 管理员处理投诉时锁定投诉记录。
     *
     * order_complaint 没有 version 字段，
     * 因此使用行锁防止两个管理员同时处理同一投诉。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            complaint_no,
            order_id,
            order_no,
            user_id,
            runner_id,
            complaint_type,
            complaint_content,
            complaint_status,
            handle_user,
            handle_time,
            handle_result,
            refund_amount,
            penalty_amount,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_complaint
        WHERE id = #{complaintId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderComplaint selectByIdForUpdate(
            @Param("complaintId") Long complaintId
    );
}