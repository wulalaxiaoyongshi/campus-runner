package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeConversation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 实时会话 Mapper。
 */
@Mapper
public interface RealtimeConversationMapper
        extends BaseMapper<RealtimeConversation> {

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            conversation_no,
            conversation_type,
            order_id,
            order_no,
            title,
            user_id,
            runner_id,
            conversation_status,
            mute_reason,
            muted_by,
            muted_time,
            last_message_id,
            last_message_no,
            last_message_type,
            last_message_preview,
            last_message_time,
            user_unread_count,
            runner_unread_count,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM realtime_conversation
        WHERE id = #{conversationId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RealtimeConversation selectByIdForUpdate(
            @Param("conversationId") Long conversationId
    );

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            conversation_no,
            conversation_type,
            order_id,
            order_no,
            title,
            user_id,
            runner_id,
            conversation_status,
            mute_reason,
            muted_by,
            muted_time,
            last_message_id,
            last_message_no,
            last_message_type,
            last_message_preview,
            last_message_time,
            user_unread_count,
            runner_unread_count,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM realtime_conversation
        WHERE conversation_type = #{conversationType}
          AND order_id = #{orderId}
          AND deleted = 0
        LIMIT 1
        """)
    RealtimeConversation selectByOrder(
            @Param("conversationType") String conversationType,
            @Param("orderId") Long orderId
    );

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            conversation_no,
            conversation_type,
            order_id,
            order_no,
            title,
            user_id,
            runner_id,
            conversation_status,
            mute_reason,
            muted_by,
            muted_time,
            last_message_id,
            last_message_no,
            last_message_type,
            last_message_preview,
            last_message_time,
            user_unread_count,
            runner_unread_count,
            version,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM realtime_conversation
        WHERE conversation_type = #{conversationType}
          AND order_id = #{orderId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RealtimeConversation selectByOrderForUpdate(
            @Param("conversationType") String conversationType,
            @Param("orderId") Long orderId
    );
}