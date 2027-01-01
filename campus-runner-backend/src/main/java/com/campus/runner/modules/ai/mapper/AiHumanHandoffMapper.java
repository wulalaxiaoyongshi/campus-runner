package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiHumanHandoff;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AiHumanHandoffMapper extends BaseMapper<AiHumanHandoff> {

    @Select("""
        SELECT *
        FROM ai_human_handoff
        WHERE id = #{conversationId}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiHumanHandoff selectByIdForUpdate(
            @Param("conversationId") Long conversationId
    );

    @Select("""
        SELECT *
        FROM ai_human_handoff
        WHERE session_id = #{sessionId}
          AND open_flag = 1
          AND deleted = 0
        LIMIT 1
        """)
    AiHumanHandoff selectOpenBySessionId(
            @Param("sessionId") Long sessionId
    );

    @Update("""
        UPDATE ai_human_handoff
        SET status = #{status},
            agent_admin_id = #{agentAdminId},
            agent_admin_name = #{agentAdminName},
            takeover_time = #{now},
            update_user = #{agentAdminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{conversationId}
          AND status = 'WAITING'
          AND version = #{version}
          AND deleted = 0
        """)
    int takeover(
            @Param("conversationId") Long conversationId,
            @Param("status") String status,
            @Param("agentAdminId") Long agentAdminId,
            @Param("agentAdminName") String agentAdminName,
            @Param("version") Integer version,
            @Param("now") java.time.LocalDateTime now
    );

    @Update("""
        UPDATE ai_human_handoff
        SET status = #{status},
            agent_admin_id = #{targetAdminId},
            agent_admin_name = #{targetAdminName},
            transfer_time = #{now},
            update_user = #{operatorAdminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{conversationId}
          AND status IN ('ACTIVE', 'TRANSFERRED')
          AND version = #{version}
          AND deleted = 0
        """)
    int transfer(
            @Param("conversationId") Long conversationId,
            @Param("status") String status,
            @Param("targetAdminId") Long targetAdminId,
            @Param("targetAdminName") String targetAdminName,
            @Param("operatorAdminId") Long operatorAdminId,
            @Param("version") Integer version,
            @Param("now") java.time.LocalDateTime now
    );

    @Update("""
        UPDATE ai_human_handoff
        SET status = #{status},
            resolution_code = #{resolutionCode},
            resolution = #{resolution},
            close_time = #{now},
            open_flag = 0,
            update_user = #{operatorAdminId},
            update_time = #{now},
            version = version + 1
        WHERE id = #{conversationId}
          AND status IN ('ACTIVE', 'TRANSFERRED')
          AND version = #{version}
          AND deleted = 0
        """)
    int close(
            @Param("conversationId") Long conversationId,
            @Param("status") String status,
            @Param("resolutionCode") String resolutionCode,
            @Param("resolution") String resolution,
            @Param("operatorAdminId") Long operatorAdminId,
            @Param("version") Integer version,
            @Param("now") java.time.LocalDateTime now
    );
}
