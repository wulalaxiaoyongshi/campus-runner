package com.campus.runner.modules.timeout.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import java.time.LocalDateTime;

/**
 * Outbox 事件 Mapper。
 */
@Mapper
public interface OutboxEventMapper extends BaseMapper<OutboxEvent> {

    /** 同一个任务的提前投递沿用已绑定事件和 MQ keys。保留上一次发送凭据和失败计数。 */
    @Update("""
        UPDATE outbox_event
        SET event_status = IF(event_status = 1, 0, event_status),
            next_retry_time = GREATEST(COALESCE(next_retry_time, #{due}), #{due}),
            scheduled_time = #{due}, version = version + 1, update_time = NOW(3)
        WHERE id = #{id} AND aggregate_type = 'ORDER_TIMEOUT_TASK' AND aggregate_id = #{taskId}
          AND event_type IN ('ORDER_TIMEOUT_CREATED','ORDER_TIMEOUT_REPUBLISH')
          AND event_status IN (0,1,2) AND deleted = 0
        """)
    int deferTimeoutDelivery(@Param("id") Long id, @Param("taskId") Long taskId,
                             @Param("due") LocalDateTime due);

    /**
     * 事件业务键冲突时只读复用，避免旧快照和共享锁升级。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            event_no,
            event_key,
            event_type,
            aggregate_type,
            aggregate_id,
            aggregate_no,
            mq_topic,
            mq_tag,
            mq_keys,
            event_payload,
            event_status,
            scheduled_time,
            published_time,
            retry_count,
            max_retry_count,
            next_retry_time,
            rocketmq_message_id,
            fail_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM outbox_event
        WHERE event_key = #{eventKey}
          AND deleted = 0
        LIMIT 1
        FOR SHARE
        """)
    OutboxEvent selectByEventKeyForShare(
            @Param("eventKey") String eventKey
    );

    /**
     * 根据 ID 加锁查询。
     */
    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            event_no,
            event_key,
            event_type,
            aggregate_type,
            aggregate_id,
            aggregate_no,
            mq_topic,
            mq_tag,
            mq_keys,
            event_payload,
            event_status,
            scheduled_time,
            published_time,
            retry_count,
            max_retry_count,
            next_retry_time,
            rocketmq_message_id,
            fail_reason,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM outbox_event
        WHERE id = #{id}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    OutboxEvent selectByIdForUpdate(
            @Param("id") Long id
    );
}
