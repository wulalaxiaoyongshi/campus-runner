package com.campus.runner.modules.timeout.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.timeout.entity.OrderTimeoutTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 订单超时任务 Mapper。
 */
@Mapper
public interface OrderTimeoutTaskMapper
        extends BaseMapper<OrderTimeoutTask> {

    /**
     * 根据任务 ID 加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_no,
            rule_code,
            order_id,
            order_no,
            user_id,
            runner_id,
            origin_order_status,
            origin_pay_status,
            origin_fund_status,
            timeout_minutes,
            timeout_time,
            timeout_action,
            task_status,
            process_time,
            process_result,
            fail_reason,
            retry_count,
            max_retry_count,
            next_retry_time,
            outbox_event_id,
            rocketmq_message_id,
            rocketmq_topic,
            rocketmq_tag,
            cancel_user,
            cancel_time,
            cancel_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_timeout_task
        WHERE id = #{taskId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OrderTimeoutTask selectByIdForUpdate(
            @Param("taskId") Long taskId
    );

    /**
     * 插入发生业务唯一键冲突后，用共享当前读复用已提交的任务。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            task_no,
            rule_code,
            order_id,
            order_no,
            user_id,
            runner_id,
            origin_order_status,
            origin_pay_status,
            origin_fund_status,
            timeout_minutes,
            timeout_time,
            timeout_action,
            task_status,
            process_time,
            process_result,
            fail_reason,
            retry_count,
            max_retry_count,
            next_retry_time,
            outbox_event_id,
            rocketmq_message_id,
            rocketmq_topic,
            rocketmq_tag,
            cancel_user,
            cancel_time,
            cancel_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM order_timeout_task
        WHERE order_id = #{orderId}
          AND rule_code = #{ruleCode}
          AND deleted = 0
        LIMIT 1
        FOR SHARE
        """)
    OrderTimeoutTask selectByOrderIdAndRuleCodeForShare(
            @Param("orderId") Long orderId,
            @Param("ruleCode") String ruleCode
    );
}
