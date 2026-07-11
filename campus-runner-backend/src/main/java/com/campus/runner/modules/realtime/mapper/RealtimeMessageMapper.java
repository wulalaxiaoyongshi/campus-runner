package com.campus.runner.modules.realtime.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.realtime.entity.RealtimeMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 实时消息 Mapper。
 */
@Mapper
public interface RealtimeMessageMapper
        extends BaseMapper<RealtimeMessage> {

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            message_no,
            conversation_id,
            conversation_no,
            order_id,
            order_no,
            sender_type,
            sender_id,
            sender_name_snapshot,
            sender_avatar_snapshot,
            receiver_type,
            receiver_id,
            message_type,
            content,
            file_id,
            file_url,
            file_name,
            longitude,
            latitude,
            accuracy,
            location_name,
            client_message_id,
            message_status,
            audit_status,
            recalled_time,
            recall_reason,
            extra_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM realtime_message
        WHERE id = #{messageId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    RealtimeMessage selectByIdForUpdate(
            @Param("messageId") Long messageId
    );

    @Select("""
        SELECT
            id,
            school_id,
            campus_id,
            message_no,
            conversation_id,
            conversation_no,
            order_id,
            order_no,
            sender_type,
            sender_id,
            sender_name_snapshot,
            sender_avatar_snapshot,
            receiver_type,
            receiver_id,
            message_type,
            content,
            file_id,
            file_url,
            file_name,
            longitude,
            latitude,
            accuracy,
            location_name,
            client_message_id,
            message_status,
            audit_status,
            recalled_time,
            recall_reason,
            extra_json,
            create_time,
            update_time,
            create_user,
            update_user,
            deleted
        FROM realtime_message
        WHERE conversation_id = #{conversationId}
          AND sender_type = #{senderType}
          AND sender_id = #{senderId}
          AND client_message_id = #{clientMessageId}
          AND deleted = 0
        LIMIT 1
        """)
    RealtimeMessage selectByClientMessageId(
            @Param("conversationId") Long conversationId,
            @Param("senderType") String senderType,
            @Param("senderId") Long senderId,
            @Param("clientMessageId") String clientMessageId
    );
}