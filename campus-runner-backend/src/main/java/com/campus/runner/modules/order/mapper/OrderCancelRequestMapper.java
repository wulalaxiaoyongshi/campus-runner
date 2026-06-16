package com.campus.runner.modules.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.order.entity.OrderCancelRequest;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单取消申请 Mapper。
 */
@Mapper
public interface OrderCancelRequestMapper
        extends BaseMapper<OrderCancelRequest> {

    /**
     * 根据 ID 查询并锁定取消申请。
     *
     * 为什么使用 FOR UPDATE：
     *
     * order_cancel_request 表当前没有 version 字段，
     * 无法通过乐观锁防止两个管理员同时处理。
     *
     * 使用 FOR UPDATE 后：
     *
     * 管理员 A 获得行锁并开始处理；
     * 管理员 B 必须等待管理员 A 提交；
     * 管理员 B 获取锁后会发现状态已经不是待处理，
     * 从而拒绝重复处理。
     *
     * 注意：
     * 调用此方法时必须处于数据库事务中。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            cancel_no,
            order_id,
            order_no,
            requester_type,
            requester_id,
            cancel_reason_type,
            cancel_reason,
            cancel_status,
            handle_user,
            handle_time,
            handle_result,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_cancel_request
        WHERE id = #{cancelRequestId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderCancelRequest selectByIdForUpdate(
            @Param("cancelRequestId") Long cancelRequestId
    );
}