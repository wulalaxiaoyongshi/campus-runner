package com.campus.runner.modules.ai.cache;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.entity.AiPromptTemplate;
import com.campus.runner.modules.ai.entity.AiToolDefinition;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;

/**
 * P11 AI 缓存服务。
 *
 * 当前统一使用 StringRedisTemplate + JSON 字符串。
 *
 * 好处：
 * 1. Redis 中看到的是可读 JSON。
 * 2. 避免 RedisTemplate<Object> 序列化不一致。
 * 3. 后续排查 AI 配置缓存更方便。
 */
@Service
@RequiredArgsConstructor
public class AiCacheService {

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    private final AiRedisKeyBuilder keyBuilder;

    private final AiProperties aiProperties;

    // =========================================================
    // AI 模型配置缓存
    // =========================================================

    /**
     * 获取 AI 模型配置缓存。
     */
    public AiModelConfig getModelConfig(String profileCode) {

        if (!StringUtils.hasText(profileCode)) {
            return null;
        }

        String key =
                keyBuilder.modelConfigKey(
                        profileCode
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                AiModelConfig.class
        );
    }

    /**
     * 写入 AI 模型配置缓存。
     */
    public void putModelConfig(
            String profileCode,
            AiModelConfig config) {

        if (!StringUtils.hasText(profileCode)
                || config == null) {
            return;
        }

        String key =
                keyBuilder.modelConfigKey(
                        profileCode
                );

        setJson(
                key,
                config,
                ttlSeconds(
                        aiProperties
                                .getCache()
                                .getModelConfigTtlSeconds()
                )
        );
    }

    /**
     * 删除 AI 模型配置缓存。
     */
    public void evictModelConfig(String profileCode) {

        if (!StringUtils.hasText(profileCode)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.modelConfigKey(
                        profileCode
                )
        );
    }

    // =========================================================
    // AI 工具白名单缓存
    // =========================================================

    /**
     * 获取全部 AI 工具缓存。
     */
    public List<AiToolDefinition> getAllTools() {

        String key =
                keyBuilder.allToolsKey();

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readList(
                json,
                new TypeReference<List<AiToolDefinition>>() {
                }
        );
    }

    /**
     * 写入全部 AI 工具缓存。
     */
    public void putAllTools(
            List<AiToolDefinition> tools) {

        if (tools == null) {
            return;
        }

        String key =
                keyBuilder.allToolsKey();

        setJson(
                key,
                tools,
                ttlSeconds(
                        aiProperties
                                .getCache()
                                .getToolDefinitionTtlSeconds()
                )
        );
    }

    /**
     * 删除全部 AI 工具缓存。
     */
    public void evictAllTools() {

        stringRedisTemplate.delete(
                keyBuilder.allToolsKey()
        );
    }

    /**
     * 获取单个 AI 工具缓存。
     */
    public AiToolDefinition getTool(String toolName) {

        if (!StringUtils.hasText(toolName)) {
            return null;
        }

        String key =
                keyBuilder.toolKey(
                        toolName
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                AiToolDefinition.class
        );
    }

    /**
     * 写入单个 AI 工具缓存。
     */
    public void putTool(
            String toolName,
            AiToolDefinition toolDefinition) {

        if (!StringUtils.hasText(toolName)
                || toolDefinition == null) {
            return;
        }

        String key =
                keyBuilder.toolKey(
                        toolName
                );

        setJson(
                key,
                toolDefinition,
                ttlSeconds(
                        aiProperties
                                .getCache()
                                .getToolDefinitionTtlSeconds()
                )
        );
    }

    /**
     * 删除单个 AI 工具缓存。
     */
    public void evictTool(String toolName) {

        if (!StringUtils.hasText(toolName)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.toolKey(
                        toolName
                )
        );
    }

    /**
     * 获取已启用 AI 工具缓存。
     *
     * 当前 P11 后台接口暂时不用，
     * 后续真正 Tool Calling 执行前会用。
     */
    public List<AiToolDefinition> getEnabledTools() {

        String key =
                keyBuilder.enabledToolsKey();

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readList(
                json,
                new TypeReference<List<AiToolDefinition>>() {
                }
        );
    }

    /**
     * 写入已启用 AI 工具缓存。
     */
    public void putEnabledTools(
            List<AiToolDefinition> tools) {

        if (tools == null) {
            return;
        }

        String key =
                keyBuilder.enabledToolsKey();

        setJson(
                key,
                tools,
                ttlSeconds(
                        aiProperties
                                .getCache()
                                .getToolDefinitionTtlSeconds()
                )
        );
    }

    /**
     * 删除已启用 AI 工具缓存。
     */
    public void evictEnabledTools() {

        stringRedisTemplate.delete(
                keyBuilder.enabledToolsKey()
        );
    }

    /**
     * 修改工具配置后统一清理工具相关缓存。
     */
    public void evictToolCaches(String toolName) {

        evictTool(toolName);
        evictAllTools();
        evictEnabledTools();
    }

    // =========================================================
    // Prompt 模板缓存，当前 P11 先预留
    // =========================================================

    public AiPromptTemplate getPromptByScene(String scene) {

        if (!StringUtils.hasText(scene)) {
            return null;
        }

        String key =
                keyBuilder.promptBySceneKey(
                        scene
                );

        String json =
                stringRedisTemplate
                        .opsForValue()
                        .get(key);

        return readObject(
                json,
                AiPromptTemplate.class
        );
    }

    public void putPromptByScene(
            String scene,
            AiPromptTemplate promptTemplate) {

        if (!StringUtils.hasText(scene)
                || promptTemplate == null) {
            return;
        }

        String key =
                keyBuilder.promptBySceneKey(
                        scene
                );

        setJson(
                key,
                promptTemplate,
                ttlSeconds(
                        aiProperties
                                .getCache()
                                .getPromptTemplateTtlSeconds()
                )
        );
    }

    public void evictPromptByScene(String scene) {

        if (!StringUtils.hasText(scene)) {
            return;
        }

        stringRedisTemplate.delete(
                keyBuilder.promptBySceneKey(
                        scene
                )
        );
    }

    // =========================================================
    // JSON 工具方法
    // =========================================================

    private void setJson(
            String key,
            Object value,
            long ttlSeconds) {

        if (!StringUtils.hasText(key)
                || value == null) {
            return;
        }

        try {
            String json =
                    objectMapper.writeValueAsString(
                            value
                    );

            stringRedisTemplate
                    .opsForValue()
                    .set(
                            key,
                            json,
                            Duration.ofSeconds(
                                    ttlSeconds
                            )
                    );

        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "AI缓存序列化失败"
            );
        }
    }

    private <T> T readObject(
            String json,
            Class<T> clazz) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    clazz
            );
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private <T> T readList(
            String json,
            TypeReference<T> typeReference) {

        if (!StringUtils.hasText(json)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    json,
                    typeReference
            );
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private long ttlSeconds(Long ttlSeconds) {

        if (ttlSeconds == null || ttlSeconds <= 0) {
            return 60L;
        }

        return ttlSeconds;
    }
}