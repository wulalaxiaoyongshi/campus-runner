package com.campus.runner.modules.ai.rag.deepseek;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DeepSeek Chat 客户端。
 *
 * P12 当前主要做检索测试，暂时不强依赖生成回答。
 * P13 AI客服、P14投诉助手会真正使用它。
 */
@Component
@RequiredArgsConstructor
public class DeepSeekChatClient {

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    public String chat(
            String systemPrompt,
            String userPrompt) {

        return chat(null, systemPrompt, userPrompt);
    }

    /**
     * Profile-aware overload used by P14. Existing callers keep using the
     * global DeepSeek configuration through the two-argument method.
     */
    public String chat(AiModelConfig modelConfig, String systemPrompt, String userPrompt) {

        if (!StringUtils.hasText(userPrompt)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "用户提示词不能为空"
            );
        }

        try {
            Map<String, Object> systemMessage = new LinkedHashMap<>();
            systemMessage.put("role", "system");
            systemMessage.put("content", StringUtils.hasText(systemPrompt) ? systemPrompt : "You are a helpful assistant.");

            Map<String, Object> userMessage = new LinkedHashMap<>();
            userMessage.put("role", "user");
            userMessage.put("content", userPrompt);

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model",
                            modelConfig != null && StringUtils.hasText(modelConfig.getChatModel())
                            ? modelConfig.getChatModel()
                            : aiProperties.getKnowledge().getDeepseek().getChatModel()
            );
            body.put(
                    "messages",
                    List.of(systemMessage, userMessage)
            );
            body.put("stream", false);
            if (modelConfig != null && modelConfig.getTemperature() != null) {
                body.put("temperature", modelConfig.getTemperature());
            }
            if (modelConfig != null && modelConfig.getMaxTokens() != null) {
                body.put("max_tokens", modelConfig.getMaxTokens());
            }

            String requestJson = objectMapper.writeValueAsString(body);

            HttpRequest request =
                    HttpRequest
                            .newBuilder()
                            .uri(URI.create(deepSeekUrl(aiProperties.getKnowledge().getDeepseek().getChatPath())))
                            .timeout(Duration.ofSeconds(timeoutSeconds(modelConfig)))
                            .header("Content-Type", "application/json")
                            .header("Authorization", "Bearer " + apiKey(modelConfig))
                            .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                            .build();

            HttpResponse<String> response =
                    httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                        "DeepSeek Chat调用失败，status="
                                + response.statusCode()
                                + "，body="
                                + safeBody(response.body())
                );
            }

            JsonNode root = objectMapper.readTree(response.body());

            JsonNode choices = root.path("choices");

            if (!choices.isArray()
                    || choices.isEmpty()) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                        "DeepSeek Chat响应为空"
                );
            }

            return choices
                    .get(0)
                    .path("message")
                    .path("content")
                    .asText();

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "DeepSeek Chat调用异常：" + exception.getMessage()
            );
        }
    }

    private String deepSeekUrl(String path) {

        String baseUrl =
                aiProperties
                        .getKnowledge()
                        .getDeepseek()
                        .getBaseUrl();

        if (!StringUtils.hasText(baseUrl)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "DeepSeek baseUrl未配置"
            );
        }

        baseUrl =
                baseUrl.trim();

        if (baseUrl.endsWith("/")) {
            baseUrl =
                    baseUrl.substring(
                            0,
                            baseUrl.length() - 1
                    );
        }

        if (!StringUtils.hasText(path)) {
            path = "/chat/completions";
        }

        if (!path.startsWith("/")) {
            path =
                    "/" + path;
        }

        return baseUrl + path;
    }

    private String apiKey(AiModelConfig modelConfig) {

        if (modelConfig != null && StringUtils.hasText(modelConfig.getSecretRef())) {
            String profileApiKey = System.getenv(modelConfig.getSecretRef().trim());
            if (StringUtils.hasText(profileApiKey)) {
                return profileApiKey.trim();
            }
        }

        String configuredApiKey =
                aiProperties
                        .getKnowledge()
                        .getDeepseek()
                        .getApiKey();

        if (StringUtils.hasText(configuredApiKey)) {
            return configuredApiKey.trim();
        }

        String ref = modelConfig != null && StringUtils.hasText(modelConfig.getSecretRef())
                ? modelConfig.getSecretRef()
                : aiProperties.getKnowledge().getDeepseek().getApiKeyRef();

        if (!StringUtils.hasText(ref)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_SECRET_REF_INVALID,
                    "DeepSeek apiKeyRef未配置"
            );
        }

        String apiKey =
                System.getenv(
                        ref.trim()
                );

        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_SECRET_REF_INVALID,
                    "未读取到DeepSeek API Key环境变量：" + ref
            );
        }

        return apiKey.trim();
    }

    private long timeoutSeconds(AiModelConfig modelConfig) {

        if (modelConfig != null && modelConfig.getTimeoutSeconds() != null
                && modelConfig.getTimeoutSeconds() > 0) {
            return modelConfig.getTimeoutSeconds().longValue();
        }

        Integer value =
                aiProperties
                        .getKnowledge()
                        .getDeepseek()
                        .getTimeoutSeconds();

        return value == null || value <= 0
                ? 60L
                : value.longValue();
    }

    private String safeBody(String body) {

        if (!StringUtils.hasText(body)) {
            return "";
        }

        if (body.length() <= 500) {
            return body;
        }

        return body.substring(0, 500);
    }
}
