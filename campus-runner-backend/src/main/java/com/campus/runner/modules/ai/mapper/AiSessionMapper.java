package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface AiSessionMapper extends BaseMapper<AiSession> {

    @Select("""
        SELECT *
        FROM ai_session
        WHERE session_no = #{sessionNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiSession selectBySessionNo(
            @Param("sessionNo") String sessionNo
    );

    @Select("""
        SELECT *
        FROM ai_session
        WHERE id = #{sessionId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiSession selectByIdForUpdate(
            @Param("sessionId") Long sessionId
    );

    @Select("""
        SELECT *
        FROM ai_session
        WHERE id = #{sessionId}
          AND admin_id = #{adminId}
          AND scene = #{scene}
          AND deleted = 0
        LIMIT 1
        """)
    AiSession selectOwnedSession(
            @Param("sessionId") Long sessionId,
            @Param("adminId") Long adminId,
            @Param("scene") String scene
    );

    @Update("""
        UPDATE ai_session
        SET last_message_time = #{lastMessageTime},
            update_user = #{adminId},
            update_time = #{lastMessageTime},
            version = version + 1
        WHERE id = #{sessionId}
          AND admin_id = #{adminId}
          AND scene = #{scene}
          AND deleted = 0
        """)
    int touchLastQuery(
            @Param("sessionId") Long sessionId,
            @Param("adminId") Long adminId,
            @Param("scene") String scene,
            @Param("lastMessageTime") LocalDateTime lastMessageTime
    );
}
