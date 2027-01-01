package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.cache.AiCacheService;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.entity.AiPromptTemplate;
import com.campus.runner.modules.ai.enums.AiOrderErrorCode;
import com.campus.runner.modules.ai.mapper.AiModelConfigMapper;
import com.campus.runner.modules.ai.mapper.AiPromptTemplateMapper;
import com.campus.runner.modules.ai.rag.deepseek.DeepSeekChatClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class AiOrderDraftParseOrchestrator {
    private static final Set<String> ALLOWED_FIELDS = Set.of(
            "intent", "categoryText", "pickupLocationText", "pickupAddressDetail", "pickupCode",
            "deliveryLocationText", "deliveryAddressDetail", "contactName", "contactPhone",
            "itemDescription", "orderRemark", "expectedDeliveryTimeText", "weightKg",
            "budgetText", "confidence", "clarificationHints");

    private final AiProperties aiProperties;
    private final AiCacheService aiCacheService;
    private final AiModelConfigMapper modelConfigMapper;
    private final AiPromptTemplateMapper promptTemplateMapper;
    private final DeepSeekChatClient deepSeekChatClient;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    public AiOrderParseOutcome parse(String userText, Map<String, Object> context, AiOrderIntentModelResult previous) {
        if (!Boolean.TRUE.equals(aiProperties.getOrderDraft().getEnabled())) {
            throw new BusinessException(ErrorCodeEnum.AI_CUSTOMER_SERVICE_UNAVAILABLE, "智能下单暂未启用");
        }
        AiPromptTemplate prompt = loadPrompt();
        AiModelConfig model = loadDeepSeekModel();
        String systemPrompt = prompt.getSystemPrompt() + "\n" +
                "仅输出JSON对象；不得输出数据库ID、价格、订单状态或可执行代码。" +
                "字段仅限intent,categoryText,pickupLocationText,pickupAddressDetail,pickupCode," +
                "deliveryLocationText,deliveryAddressDetail,contactName,contactPhone,itemDescription," +
                "orderRemark,expectedDeliveryTimeText,weightKg,budgetText,confidence,clarificationHints。";
        String userPrompt = "<user_order_text>\n" + userText + "\n</user_order_text>\n<context>\n"
                + json(context) + "\n</context>\n<previous_semantic>\n" + json(previous)
                + "\n</previous_semantic>\n不确定的字段返回null，不要猜测。intent只能是CREATE_ORDER或UNKNOWN。";
        long start = System.currentTimeMillis();
        meterRegistry.counter("campus_ai_order_draft_parse_total").increment();
        try {
            String raw = model == null
                    ? deepSeekChatClient.chat(systemPrompt, userPrompt)
                    : deepSeekChatClient.chat(model, systemPrompt, userPrompt);
            AiOrderIntentModelResult result = parseResult(raw);
            validateResult(result);
            long latency = System.currentTimeMillis() - start;
            meterRegistry.timer("campus_ai_order_draft_parse_latency_seconds")
                    .record(Duration.ofMillis(latency));
            meterRegistry.counter("campus_ai_order_draft_parse_success_total").increment();
            return AiOrderParseOutcome.builder()
                    .semantic(result)
                    .modelProfileCode(aiProperties.getOrderDraft().getModelProfileCode())
                    .modelName(model == null ? aiProperties.getKnowledge().getDeepseek().getChatModel() : model.getChatModel())
                    .promptVersion(prompt.getVersionNo())
                    .inputTokens(estimate(userPrompt))
                    .outputTokens(estimate(raw))
                    .latencyMs(latency)
                    .build();
        } catch (BusinessException exception) {
            meterRegistry.counter("campus_ai_order_draft_parse_fail_total").increment();
            throw exception;
        } catch (Exception exception) {
            meterRegistry.counter("campus_ai_order_draft_parse_fail_total").increment();
            throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        }
    }

    private AiPromptTemplate loadPrompt() {
        String scene = aiProperties.getOrderDraft().getPromptScene();
        AiPromptTemplate prompt = aiCacheService.getPromptByScene(scene);
        if (prompt == null) {
            prompt = promptTemplateMapper.selectLatestPublishedByScene(scene);
            if (prompt != null) aiCacheService.putPromptByScene(scene, prompt);
        }
        if (prompt == null || prompt.getSystemPrompt() == null) {
            throw new BusinessException(ErrorCodeEnum.AI_PROMPT_TEMPLATE_NOT_FOUND);
        }
        return prompt;
    }

    private AiModelConfig loadDeepSeekModel() {
        String code = aiProperties.getOrderDraft().getModelProfileCode();
        AiModelConfig model = aiCacheService.getModelConfig(code);
        if (model == null) {
            model = modelConfigMapper.selectByProfileCode(code);
            if (model != null) aiCacheService.putModelConfig(code, model);
        }
        return model != null && Integer.valueOf(1).equals(model.getEnabled())
                && "DEEPSEEK".equalsIgnoreCase(model.getProvider()) ? model : null;
    }

    private AiOrderIntentModelResult parseResult(String raw) throws Exception {
        String json = raw == null ? "" : raw.trim();
        if (json.startsWith("```")) {
            int start = json.indexOf('\n');
            int end = json.lastIndexOf("```");
            if (start >= 0 && end > start) json = json.substring(start + 1, end).trim();
        }
        JsonNode node = objectMapper.readTree(json);
        if (!node.isObject()) throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        node.fieldNames().forEachRemaining(name -> {
            if (!ALLOWED_FIELDS.contains(name)) throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED);
        });
        return objectMapper.treeToValue(node, AiOrderIntentModelResult.class);
    }

    private void validateResult(AiOrderIntentModelResult result) {
        if (result == null || !"CREATE_ORDER".equals(result.getIntent())) {
            throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        }
        if (result.getConfidence() == null || result.getConfidence().compareTo(BigDecimal.ZERO) < 0
                || result.getConfidence().compareTo(BigDecimal.ONE) > 0) {
            throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        }
        if (result.getWeightKg() != null && result.getWeightKg().compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(AiOrderErrorCode.INTENT_NOT_RECOGNIZED);
        }
    }

    private String json(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception exception) { throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "AI下单上下文序列化失败"); }
    }

    private int estimate(String text) { return text == null ? 0 : Math.max(1, text.length() / 4); }
}
