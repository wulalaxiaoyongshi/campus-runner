package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiToolDefinition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * P11 AI 工具白名单 Mapper。
 */
@Mapper
public interface AiToolDefinitionMapper
        extends BaseMapper<AiToolDefinition> {

    @Select("""
        SELECT *
        FROM ai_tool_definition
        WHERE tool_name = #{toolName}
          AND deleted = 0
        LIMIT 1
        """)
    AiToolDefinition selectByToolName(
            @Param("toolName") String toolName
    );

    @Select("""
        SELECT *
        FROM ai_tool_definition
        WHERE tool_name = #{toolName}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiToolDefinition selectByToolNameForUpdate(
            @Param("toolName") String toolName
    );

    @Select("""
        SELECT *
        FROM ai_tool_definition
        WHERE enabled = 1
          AND deleted = 0
        ORDER BY risk_level ASC, tool_name ASC
        """)
    List<AiToolDefinition> selectEnabledTools();
}