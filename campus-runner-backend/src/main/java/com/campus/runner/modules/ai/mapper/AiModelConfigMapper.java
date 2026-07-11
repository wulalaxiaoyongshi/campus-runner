package com.campus.runner.modules.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * P11 AI 模型配置 Mapper。
 */
@Mapper
public interface AiModelConfigMapper
        extends BaseMapper<AiModelConfig> {

    @Select("""
        SELECT *
        FROM ai_model_config
        WHERE profile_code = #{profileCode}
          AND deleted = 0
        LIMIT 1
        """)
    AiModelConfig selectByProfileCode(
            @Param("profileCode") String profileCode
    );

    @Select("""
        SELECT *
        FROM ai_model_config
        WHERE profile_code = #{profileCode}
          AND deleted = 0
        LIMIT 1
        FOR UPDATE
        """)
    AiModelConfig selectByProfileCodeForUpdate(
            @Param("profileCode") String profileCode
    );
}