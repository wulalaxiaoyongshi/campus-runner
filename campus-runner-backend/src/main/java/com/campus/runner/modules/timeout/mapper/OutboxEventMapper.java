package com.campus.runner.modules.timeout.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Outbox 事件 Mapper。
 */
@Mapper
public interface OutboxEventMapper extends BaseMapper<OutboxEvent> {

    /**
     * 根据 eventKey 加锁查询。
     *
     * 使用场景：
     * 创建 Outbox 事件时防止重复创建。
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
        FOR UPDATE
        """)
    OutboxEvent selectByEventKeyForUpdate(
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