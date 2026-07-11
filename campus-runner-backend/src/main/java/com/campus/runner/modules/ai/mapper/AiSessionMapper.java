package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P11 AI 会话 Mapper。
 */
@Mapper
public interface AiSessionMapper
        extends BaseMapper<AiSession> {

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
}