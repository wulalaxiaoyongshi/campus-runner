package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AiMessageMapper extends BaseMapper<AiMessage> {

    @Select("""
        SELECT *
        FROM ai_message
        WHERE id = #{messageId}
          AND deleted = 0
        LIMIT 1
        """)
    AiMessage selectByMessageId(@Param("messageId") Long messageId);

    @Select("""
        SELECT *
        FROM ai_message
        WHERE session_id = #{sessionId}
          AND role = #{role}
          AND request_id = #{requestId}
          AND deleted = 0
        LIMIT 1
        """)
    AiMessage selectBySessionRoleRequest(
            @Param("sessionId") Long sessionId,
            @Param("role") String role,
            @Param("requestId") String requestId
    );

    @Select("""
        SELECT *
        FROM ai_message
        WHERE session_id = #{sessionId}
          AND deleted = 0
        ORDER BY id DESC
        LIMIT #{limit}
        """)
    List<AiMessage> selectLatestBySession(
            @Param("sessionId") Long sessionId,
            @Param("limit") int limit
    );
}
