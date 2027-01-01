package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiToolCallLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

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

    @Select("""
        SELECT *
        FROM ai_tool_call_log
        WHERE related_query_id = #{queryId}
          AND deleted = 0
        ORDER BY create_time ASC, id ASC
        """)
    List<AiToolCallLog> selectByRelatedQueryId(
            @Param("queryId") Long queryId
    );
}
