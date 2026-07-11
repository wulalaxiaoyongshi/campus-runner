package com.campus.runner.modules.ai.cache;

import org.springframework.stereotype.Component;

/**
 * P11 AI Redis Key 构造器。
 *
 * 统一管理 AI 模块 Redis Key，避免业务代码里散落魔法字符串。
 */
@Component
public class AiRedisKeyBuilder {

    private static final String PREFIX = "AI:";

    /**
     * AI 模型配置缓存。
     *
     * AI:MODEL_CONFIG:{profileCode}
     */
    public String modelConfigKey(String profileCode) {
        return PREFIX
                + "MODEL_CONFIG:"
                + profileCode;
    }

    /**
     * 全部 AI 工具白名单缓存。
     *
     * AI:TOOLS:ALL
     */
    public String allToolsKey() {
        return PREFIX
                + "TOOLS:ALL";
    }

    /**
     * 单个 AI 工具配置缓存。
     *
     * AI:TOOL:{toolName}
     */
    public String toolKey(String toolName) {
        return PREFIX
                + "TOOL:"
                + toolName;
    }

    /**
     * 已启用 AI 工具缓存。
     *
     * AI:TOOLS:ENABLED
     *
     * 当前 P11 后台接口暂时不用，后续 AI Tool Calling 执行前会用。
     */
    public String enabledToolsKey() {
        return PREFIX
                + "TOOLS:ENABLED";
    }

    /**
     * Prompt 模板缓存。
     *
     * AI:PROMPT:{scene}
     *
     * 当前 P11 先预留。
     */
    public String promptBySceneKey(String scene) {
        return PREFIX
                + "PROMPT:"
                + scene;
    }
}