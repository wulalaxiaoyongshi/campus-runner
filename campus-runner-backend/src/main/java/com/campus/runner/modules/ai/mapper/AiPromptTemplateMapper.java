package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiPromptTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P11 AI Prompt 模板 Mapper。
 */
@Mapper
public interface AiPromptTemplateMapper
        extends BaseMapper<AiPromptTemplate> {

    @Select("""
        SELECT *
        FROM ai_prompt_template
        WHERE template_code = #{templateCode}
          AND version_no = #{versionNo}
          AND deleted = 0
        LIMIT 1
        """)
    AiPromptTemplate selectByTemplateCodeAndVersion(
            @Param("templateCode") String templateCode,
            @Param("versionNo") Integer versionNo
    );

    @Select("""
        SELECT *
        FROM ai_prompt_template
        WHERE scene = #{scene}
          AND prompt_status = 1
          AND deleted = 0
        ORDER BY version_no DESC, id DESC
        LIMIT 1
        """)
    AiPromptTemplate selectLatestPublishedByScene(
            @Param("scene") String scene
    );
}