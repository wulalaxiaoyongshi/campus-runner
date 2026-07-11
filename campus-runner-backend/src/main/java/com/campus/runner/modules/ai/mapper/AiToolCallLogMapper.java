package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiToolCallLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P11 AI 工具调用日志 Mapper。
 */
@Mapper
public interface AiToolCallLogMapper
        extends BaseMapper<AiToolCallLog> {

    @Select("""
        SELECT *
        FROM ai_tool_call_log
        WHERE tool_call_id = #{toolCallId}
          AND deleted = 0
        LIMIT 1
        """)
    AiToolCallLog selectByToolCallId(
            @Param("toolCallId") String toolCallId
    );
}