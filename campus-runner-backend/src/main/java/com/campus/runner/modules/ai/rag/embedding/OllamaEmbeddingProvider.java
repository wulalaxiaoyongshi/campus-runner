package com.campus.runner.modules.ai.rag.embedding;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.ai.knowledge",
        name = "embedding-provider",
        havingValue = "ollama"
)
public class OllamaEmbeddingProvider implements EmbeddingProvider {

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    @Override
    public List<Float> embed(String text) {

        if (!StringUtils.hasText(text)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "Embedding文本不能为空"
            );
        }

        List<List<Float>> vectors =
                embedBatch(
                        List.of(text)
                );

        if (vectors.isEmpty()) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_EMBEDDING_FAILED,
                    "Ollama Embedding结果为空"
            );
        }

        return vectors.get(0);
    }

    @Override
    public List<List<Float>> embedBatch(List<String> texts) {

        if (CollectionUtils.isEmpty(texts)) {
            return List.of();
        }

        List<String> normalizedTexts =
                texts.stream()
                        .filter(StringUtils::hasText)
                        .map(String::trim)
                        .toList();

        if (normalizedTexts.isEmpty()) {
            return List.of();
        }

        try {
            Map<String, Object> body =
                    new LinkedHashMap<>();

            body.put(
                    "model",
                    model()
            );

            /*
             * Ollama /api/embed 支持 input 为字符串或字符串数组。
             * 这里统一使用数组，方便批量索引知识切片。
             */
            body.put(
                    "input",
                    normalizedTexts
            );

            String requestJson =
                    objectMapper.writeValueAsString(
                            body
                    );

            HttpRequest request =
                    HttpRequest
                            .newBuilder()
                            .uri(
                                    URI.create(
                                            ollamaUrl()
                                    )
                            )
                            .timeout(
                                    Duration.ofSeconds(
                                            timeoutSeconds()
                                    )
                            )
                            .header(
                                    "Content-Type",
                                    "application/json"
                            )
                            .POST(
                                    HttpRequest.BodyPublishers
                                            .ofString(requestJson)
                            )
                            .build();

            HttpResponse<String> response =
                    httpClient.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_EMBEDDING_FAILED,
                        "Ollama Embedding调用失败，status="
                                + response.statusCode()
                                + "，body="
                                + safeBody(response.body())
                );
            }

            JsonNode root =
                    objectMapper.readTree(
                            response.body()
                    );

            JsonNode embeddingsNode =
                    root.path("embeddings");

            if (!embeddingsNode.isArray()) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_EMBEDDING_FAILED,
                        "Ollama Embedding响应格式不合法，缺少 embeddings"
                );
            }

            List<List<Float>> result =
                    new ArrayList<>();

            for (JsonNode embeddingNode : embeddingsNode) {
                if (!embeddingNode.isArray()) {
                    throw new BusinessException(
                            ErrorCodeEnum.AI_EMBEDDING_FAILED,
                            "Ollama Embedding向量格式不合法"
                    );
                }

                List<Float> vector =
                        new ArrayList<>();

                for (JsonNode numberNode : embeddingNode) {
                    vector.add(
                            (float) numberNode.asDouble()
                    );
                }

                validateDimension(
                        vector
                );

                result.add(
                        vector
                );
            }

            if (result.size() != normalizedTexts.size()) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_EMBEDDING_FAILED,
                        "Ollama Embedding返回数量不匹配，expected="
                                + normalizedTexts.size()
                                + "，actual="
                                + result.size()
                );
            }

            return result;

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_EMBEDDING_FAILED,
                    "Ollama Embedding调用异常：" + exception.getMessage()
            );
        }
    }

    @Override
    public String providerName() {
        return "ollama";
    }

    @Override
    public String model() {

        String model =
                aiProperties
                        .getKnowledge()
                        .getOllama()
                        .getEmbeddingModel();

        if (!StringUtils.hasText(model)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "Ollama embedding模型未配置"
            );
        }

        return model.trim();
    }

    @Override
    public int dimension() {

        Integer dimension =
                aiProperties
                        .getKnowledge()
                        .getOllama()
                        .getEmbeddingVectorSize();

        if (dimension == null || dimension <= 0) {
            return 1024;
        }

        return dimension;
    }

    private void validateDimension(List<Float> vector) {

        int expected =
                dimension();

        if (vector == null
                || vector.size() != expected) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_EMBEDDING_FAILED,
                    "Ollama Embedding向量维度不匹配，expected="
                            + expected
                            + "，actual="
                            + (vector == null ? 0 : vector.size())
            );
        }
    }

    private String ollamaUrl() {

        String baseUrl =
                aiProperties
                        .getKnowledge()
                        .getOllama()
                        .getBaseUrl();

        String path =
                aiProperties
                        .getKnowledge()
                        .getOllama()
                        .getEmbedPath();

        if (!StringUtils.hasText(baseUrl)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "Ollama baseUrl未配置"
            );
        }

        if (!StringUtils.hasText(path)) {
            path = "/api/embed";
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

        path =
                path.trim();

        if (!path.startsWith("/")) {
            path =
                    "/" + path;
        }

        return baseUrl + path;
    }

    private long timeoutSeconds() {

        Integer value =
                aiProperties
                        .getKnowledge()
                        .getOllama()
                        .getTimeoutSeconds();

        if (value == null || value <= 0) {
            return 120L;
        }

        return value.longValue();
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