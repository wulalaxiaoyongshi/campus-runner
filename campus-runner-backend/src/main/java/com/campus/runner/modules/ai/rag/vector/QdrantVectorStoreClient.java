package com.campus.runner.modules.ai.rag.vector;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.ai.knowledge",
        name = "vector-store-provider",
        havingValue = "qdrant"
)
public class QdrantVectorStoreClient implements VectorStoreClient {

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    @Override
    public void ensureCollection(
            String collection,
            int vectorSize) {

        String finalCollection =
                resolveCollection(collection);

        if (vectorSize <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant vectorSize不合法"
            );
        }

        HttpResponse<String> getResponse =
                send(
                        "GET",
                        "/collections/" + encode(finalCollection),
                        null
                );

        if (getResponse.statusCode() >= 200
                && getResponse.statusCode() < 300) {
            return;
        }

        if (getResponse.statusCode() != 404) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "检查Qdrant集合失败，status="
                            + getResponse.statusCode()
                            + "，body="
                            + safeBody(getResponse.body())
            );
        }

        try {
            Map<String, Object> vectors =
                    new LinkedHashMap<>();
            vectors.put("size", vectorSize);
            vectors.put(
                    "distance",
                    resolveDistance()
            );

            Map<String, Object> body =
                    new LinkedHashMap<>();
            body.put("vectors", vectors);

            HttpResponse<String> createResponse =
                    send(
                            "PUT",
                            "/collections/" + encode(finalCollection),
                            objectMapper.writeValueAsString(body)
                    );

            if (createResponse.statusCode() < 200
                    || createResponse.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                        "创建Qdrant集合失败，status="
                                + createResponse.statusCode()
                                + "，body="
                                + safeBody(createResponse.body())
                );
            }

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "创建Qdrant集合异常：" + exception.getMessage()
            );
        }
    }

    @Override
    public void upsertPoints(
            String collection,
            List<VectorPoint> points) {

        String finalCollection =
                resolveCollection(collection);

        if (CollectionUtils.isEmpty(points)) {
            return;
        }

        try {
            List<Map<String, Object>> pointList =
                    new ArrayList<>();

            for (VectorPoint point : points) {
                validatePoint(point);

                Map<String, Object> item =
                        new LinkedHashMap<>();

                item.put(
                        "id",
                        point.getPointId()
                );
                item.put(
                        "vector",
                        point.getVector()
                );
                item.put(
                        "payload",
                        point.getPayload() == null
                                ? Map.of()
                                : point.getPayload()
                );

                pointList.add(item);
            }

            Map<String, Object> body =
                    new LinkedHashMap<>();
            body.put(
                    "points",
                    pointList
            );

            HttpResponse<String> response =
                    send(
                            "PUT",
                            "/collections/"
                                    + encode(finalCollection)
                                    + "/points?wait=true",
                            objectMapper.writeValueAsString(body)
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                        "Qdrant写入向量失败，status="
                                + response.statusCode()
                                + "，body="
                                + safeBody(response.body())
                );
            }

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant写入向量异常：" + exception.getMessage()
            );
        }
    }

    @Override
    public List<VectorSearchResult> search(
            VectorSearchRequest request) {

        if (request == null
                || CollectionUtils.isEmpty(request.getQueryVector())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_QUERY_INVALID,
                    "检索向量不能为空"
            );
        }

        String finalCollection =
                resolveCollection(
                        request.getCollection()
                );

        int topK =
                request.getTopK() == null
                        || request.getTopK() <= 0
                        ? 5
                        : request.getTopK();

        try {
            Map<String, Object> body =
                    new LinkedHashMap<>();

            body.put(
                    "vector",
                    request.getQueryVector()
            );
            body.put(
                    "limit",
                    topK
            );
            body.put(
                    "with_payload",
                    true
            );
            body.put(
                    "with_vector",
                    false
            );

            if (request.getMinScore() != null) {
                body.put(
                        "score_threshold",
                        request.getMinScore()
                );
            }

            if (StringUtils.hasText(request.getFilterJson())) {
                JsonNode filterNode =
                        objectMapper.readTree(
                                request.getFilterJson()
                        );
                body.put(
                        "filter",
                        filterNode
                );
            }

            HttpResponse<String> response =
                    send(
                            "POST",
                            "/collections/"
                                    + encode(finalCollection)
                                    + "/points/search",
                            objectMapper.writeValueAsString(body)
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_RETRIEVAL_FAILED,
                        "Qdrant向量检索失败，status="
                                + response.statusCode()
                                + "，body="
                                + safeBody(response.body())
                );
            }

            JsonNode root =
                    objectMapper.readTree(
                            response.body()
                    );

            JsonNode resultNode =
                    root.path("result");

            if (!resultNode.isArray()) {
                return List.of();
            }

            List<VectorSearchResult> results =
                    new ArrayList<>();

            for (JsonNode item : resultNode) {
                String pointId =
                        item.path("id").asText();

                BigDecimal score =
                        item.has("score")
                                ? item.path("score").decimalValue()
                                : BigDecimal.ZERO;

                Map<String, Object> payload =
                        Map.of();

                if (item.has("payload")
                        && item.path("payload").isObject()) {
                    payload =
                            objectMapper.convertValue(
                                    item.path("payload"),
                                    new TypeReference<Map<String, Object>>() {
                                    }
                            );
                }

                results.add(
                        VectorSearchResult
                                .builder()
                                .pointId(pointId)
                                .score(score)
                                .payload(payload)
                                .build()
                );
            }

            return results;

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_RETRIEVAL_FAILED,
                    "Qdrant向量检索异常：" + exception.getMessage()
            );
        }
    }

    @Override
    public void deletePoints(
            String collection,
            List<String> pointIds) {

        String finalCollection =
                resolveCollection(collection);

        if (CollectionUtils.isEmpty(pointIds)) {
            return;
        }

        try {
            Map<String, Object> body =
                    new LinkedHashMap<>();
            body.put(
                    "points",
                    pointIds
            );

            HttpResponse<String> response =
                    send(
                            "POST",
                            "/collections/"
                                    + encode(finalCollection)
                                    + "/points/delete?wait=true",
                            objectMapper.writeValueAsString(body)
                    );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {
                throw new BusinessException(
                        ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                        "Qdrant删除向量失败，status="
                                + response.statusCode()
                                + "，body="
                                + safeBody(response.body())
                );
            }

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant删除向量异常：" + exception.getMessage()
            );
        }
    }

    @Override
    public String providerName() {
        return "qdrant";
    }

    private HttpResponse<String> send(
            String method,
            String path,
            String bodyJson) {

        try {
            HttpRequest.Builder builder =
                    HttpRequest
                            .newBuilder()
                            .uri(
                                    URI.create(
                                            qdrantUrl(path)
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
                            );

            String apiKey =
                    qdrantApiKey();

            if (StringUtils.hasText(apiKey)) {
                builder.header(
                        "api-key",
                        apiKey
                );
            }

            if ("GET".equalsIgnoreCase(method)) {
                builder.GET();
            } else if ("PUT".equalsIgnoreCase(method)) {
                builder.PUT(
                        HttpRequest.BodyPublishers.ofString(
                                bodyJson == null ? "" : bodyJson
                        )
                );
            } else if ("POST".equalsIgnoreCase(method)) {
                builder.POST(
                        HttpRequest.BodyPublishers.ofString(
                                bodyJson == null ? "" : bodyJson
                        )
                );
            } else {
                throw new BusinessException(
                        ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                        "不支持的Qdrant HTTP方法：" + method
                );
            }

            return httpClient.send(
                    builder.build(),
                    HttpResponse.BodyHandlers.ofString()
            );

        } catch (BusinessException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant请求异常：" + exception.getMessage()
            );
        }
    }

    private void validatePoint(VectorPoint point) {

        if (point == null
                || !StringUtils.hasText(point.getPointId())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant pointId不能为空"
            );
        }

        if (CollectionUtils.isEmpty(point.getVector())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant vector不能为空"
            );
        }
    }

    private String resolveCollection(String collection) {

        if (StringUtils.hasText(collection)) {
            return collection.trim();
        }

        String configured =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getCollection();

        if (!StringUtils.hasText(configured)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant collection未配置"
            );
        }

        return configured.trim();
    }

    private String resolveDistance() {

        String distance =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getDistance();

        return StringUtils.hasText(distance)
                ? distance.trim()
                : "Cosine";
    }

    private String qdrantUrl(String path) {

        String endpoint =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getEndpoint();

        if (!StringUtils.hasText(endpoint)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_VECTOR_STORE_FAILED,
                    "Qdrant endpoint未配置"
            );
        }

        endpoint =
                endpoint.trim();

        if (endpoint.endsWith("/")) {
            endpoint =
                    endpoint.substring(
                            0,
                            endpoint.length() - 1
                    );
        }

        if (!path.startsWith("/")) {
            path =
                    "/" + path;
        }

        return endpoint + path;
    }

    private String qdrantApiKey() {

        String configuredApiKey =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getApiKey();

        if (StringUtils.hasText(configuredApiKey)) {
            return configuredApiKey.trim();
        }

        String ref =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getApiKeyRef();

        if (!StringUtils.hasText(ref)) {
            return null;
        }

        String apiKey =
                System.getenv(
                        ref.trim()
                );

        return StringUtils.hasText(apiKey)
                ? apiKey.trim()
                : null;
    }

    private long timeoutSeconds() {

        Integer value =
                aiProperties
                        .getKnowledge()
                        .getQdrant()
                        .getTimeoutSeconds();

        return value == null || value <= 0
                ? 30L
                : value.longValue();
    }

    private String encode(String value) {

        return URLEncoder.encode(
                value,
                StandardCharsets.UTF_8
        );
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