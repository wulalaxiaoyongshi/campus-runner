package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiKnowledgeChunk;
import com.campus.runner.modules.ai.entity.AiKnowledgeDocument;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.mapper.AiKnowledgeChunkMapper;
import com.campus.runner.modules.ai.mapper.AiKnowledgeDocumentMapper;
import com.campus.runner.modules.ai.mapper.AiModelConfigMapper;
import com.campus.runner.modules.ai.rag.deepseek.DeepSeekChatClient;
import com.campus.runner.modules.ai.rag.embedding.EmbeddingProvider;
import com.campus.runner.modules.ai.rag.vector.VectorSearchRequest;
import com.campus.runner.modules.ai.rag.vector.VectorSearchResult;
import com.campus.runner.modules.ai.rag.vector.VectorStoreClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class AiComplaintAnalysisOrchestrator {

    private static final int DOCUMENT_PUBLISHED = 2;

    private final AiProperties aiProperties;
    private final EmbeddingProvider embeddingProvider;
    private final VectorStoreClient vectorStoreClient;
    private final AiKnowledgeChunkMapper aiKnowledgeChunkMapper;
    private final AiKnowledgeDocumentMapper aiKnowledgeDocumentMapper;
    private final AiModelConfigMapper aiModelConfigMapper;
    private final DeepSeekChatClient deepSeekChatClient;
    private final AiComplaintPromptBuilder promptBuilder;
    private final AiComplaintResultValidator resultValidator;
    private final AiComplaintContentSafetyService contentSafetyService;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    public AiComplaintAnalysisOutcome analyze(AiComplaintAnalysisContext context) {
        if (!Boolean.TRUE.equals(aiProperties.getComplaintAnalysis().getEnabled())) {
            throw new BusinessException(ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE, "AI投诉分析功能暂未启用");
        }

        meterRegistry.counter("campus_ai_complaint_analysis_total", "scene", context.getScene()).increment();
        long start = System.currentTimeMillis();

        List<Map<String, Object>> rules = retrieveRules(context);
        String prompt = promptBuilder.userPrompt(context, rules);
        AiModelConfig modelConfig = loadComplaintAnalysisProfile();
        String raw;
        try {
            raw = deepSeekChatClient.chat(modelConfig, promptBuilder.systemPrompt(), prompt);
        } catch (BusinessException exception) {
            meterRegistry.counter("campus_ai_complaint_analysis_fail_total", "scene", context.getScene()).increment();
            throw exception;
        }

        AiComplaintModelResult result = parse(raw);
        try {
            resultValidator.validate(result);
        } catch (BusinessException exception) {
            if (ErrorCodeEnum.AI_COMPLAINT_MODEL_RESULT_INVALID.getCode().equals(exception.getCode())) {
                throw new AiComplaintModelResultException(exception.getMessage(), safeRawExcerpt(raw));
            }
            throw exception;
        }
        if (rules.isEmpty() && result.getConfidence().compareTo(new BigDecimal("0.65")) > 0) {
            result.setConfidence(new BigDecimal("0.65"));
        }

        long latency = System.currentTimeMillis() - start;
        meterRegistry.counter("campus_ai_complaint_analysis_success_total", "scene", context.getScene()).increment();
        meterRegistry.counter("campus_ai_complaint_input_tokens_total", "scene", context.getScene())
                .increment(estimateTokens(prompt));
        meterRegistry.counter("campus_ai_complaint_output_tokens_total", "scene", context.getScene())
                .increment(estimateTokens(raw));
        meterRegistry.timer("campus_ai_complaint_analysis_latency_seconds", "scene", context.getScene())
                .record(java.time.Duration.ofMillis(latency));
        return AiComplaintAnalysisOutcome.builder()
                .result(result)
                .ragSources(rules.stream().map(this::sourceSummary).toList())
                .modelProfileCode(aiProperties.getComplaintAnalysis().getModelProfileCode())
                .modelName(modelConfig.getChatModel())
                .inputTokens(estimateTokens(prompt))
                .outputTokens(estimateTokens(raw))
                .latencyMs(latency)
                .build();
    }

    private List<Map<String, Object>> retrieveRules(AiComplaintAnalysisContext context) {
        try {
            List<Float> vector = embeddingProvider.embed(context.getComplaintText());
            List<VectorSearchResult> results = vectorStoreClient.search(VectorSearchRequest.builder()
                    .collection(aiProperties.getKnowledge().getQdrant().getCollection())
                    .queryVector(vector)
                    .topK(aiProperties.getComplaintAnalysis().getRagTopK())
                    .minScore(aiProperties.getComplaintAnalysis().getRagMinScore())
                    .build());
            if (CollectionUtils.isEmpty(results)) {
                meterRegistry.counter("campus_ai_complaint_rag_no_hit_total").increment();
                return List.of();
            }

            List<Map<String, Object>> rules = new ArrayList<>();
            for (VectorSearchResult hit : results) {
                AiKnowledgeChunk chunk = aiKnowledgeChunkMapper.selectByVectorPointId(hit.getPointId());
                if (chunk == null || !Objects.equals(chunk.getSchoolId(), context.getSchoolId())
                        || !Objects.equals(chunk.getCampusId(), context.getCampusId())) {
                    continue;
                }
                AiKnowledgeDocument document = aiKnowledgeDocumentMapper.selectById(chunk.getDocumentId());
                if (document == null || !Objects.equals(document.getDocumentStatus(), DOCUMENT_PUBLISHED)
                        || !Objects.equals(document.getActiveVersionId(), chunk.getVersionId())) {
                    continue;
                }
                Map<String, Object> rule = new LinkedHashMap<>();
                rule.put("documentId", document.getId());
                rule.put("title", document.getTitle());
                rule.put("category", document.getCategory());
                rule.put("chunkId", chunk.getId());
                rule.put("score", hit.getScore());
                rule.put("content", chunk.getChunkContent());
                rules.add(rule);
            }
            meterRegistry.counter(rules.isEmpty()
                    ? "campus_ai_complaint_rag_no_hit_total"
                    : "campus_ai_complaint_rag_hit_total").increment();
            return rules;
        } catch (Exception ignored) {
            meterRegistry.counter("campus_ai_complaint_rag_no_hit_total").increment();
            return List.of();
        }
    }

    private AiModelConfig loadComplaintAnalysisProfile() {
        AiModelConfig config = aiModelConfigMapper.selectByProfileCode(
                aiProperties.getComplaintAnalysis().getModelProfileCode());
        if (config == null) {
            throw new BusinessException(ErrorCodeEnum.AI_MODEL_CONFIG_NOT_FOUND, "投诉AI模型配置不存在");
        }
        if (!Integer.valueOf(1).equals(config.getEnabled())) {
            throw new BusinessException(ErrorCodeEnum.AI_MODEL_CONFIG_INVALID, "投诉AI模型配置未启用");
        }
        if (!"DEEPSEEK".equalsIgnoreCase(config.getProvider())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "投诉AI分析当前仅支持DEEPSEEK模型，实际配置为" + config.getProvider());
        }
        if (!org.springframework.util.StringUtils.hasText(config.getChatModel())) {
            throw new BusinessException(ErrorCodeEnum.AI_MODEL_CONFIG_INVALID, "投诉AI聊天模型不能为空");
        }
        return config;
    }

    private AiComplaintModelResult parse(String raw) {
        try {
            String json = raw == null ? "" : raw.trim();
            if (json.startsWith("```")) {
                int firstLine = json.indexOf('\n');
                int lastFence = json.lastIndexOf("```");
                if (firstLine >= 0 && lastFence > firstLine) {
                    json = json.substring(firstLine + 1, lastFence).trim();
                }
            }
            return objectMapper.readValue(json, AiComplaintModelResult.class);
        } catch (Exception exception) {
            throw new AiComplaintModelResultException(
                    "投诉AI分析结果无效：模型输出不是合法JSON",
                    safeRawExcerpt(raw));
        }
    }

    private String safeRawExcerpt(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String masked = contentSafetyService.mask(raw).trim();
        return masked.length() <= 4000 ? masked : masked.substring(0, 4000);
    }

    private Map<String, Object> sourceSummary(Map<String, Object> rule) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("documentId", rule.get("documentId"));
        result.put("chunkId", rule.get("chunkId"));
        result.put("title", rule.get("title"));
        result.put("score", rule.get("score"));
        return result;
    }

    private int estimateTokens(String text) {
        return text == null ? 0 : Math.max(1, text.length() / 4);
    }
}
