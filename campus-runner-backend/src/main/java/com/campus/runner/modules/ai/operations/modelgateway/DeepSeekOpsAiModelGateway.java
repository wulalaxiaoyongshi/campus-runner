package com.campus.runner.modules.ai.operations.modelgateway;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.operations.model.OpsAiModelCallResult;
import com.campus.runner.modules.ai.operations.support.OpsAiTokenEstimator;
import com.campus.runner.modules.ai.rag.deepseek.DeepSeekChatClient;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class DeepSeekOpsAiModelGateway implements OpsAiModelGateway {

    private final OpsAiModelProfileProvider profileProvider;
    private final DeepSeekChatClient deepSeekChatClient;
    private final OpsAiTokenEstimator tokenEstimator;
    private final MeterRegistry meterRegistry;

    @Override
    public OpsAiModelCallResult chat(
            String stage,
            String systemPrompt,
            String userPrompt,
            Integer promptVersion) {

        AiModelConfig config = profileProvider.loadEnabledProfile();
        long started = System.currentTimeMillis();
        meterRegistry.counter("campus_ai_ops_model_calls_total", "stage", stage).increment();

        try {
            String raw = deepSeekChatClient.chat(config, systemPrompt, userPrompt);
            long latency = System.currentTimeMillis() - started;
            meterRegistry.counter("campus_ai_ops_model_success_total", "stage", stage).increment();
            meterRegistry.timer("campus_ai_ops_model_latency", "stage", stage)
                    .record(Duration.ofMillis(latency));

            return OpsAiModelCallResult.builder()
                    .rawContent(raw)
                    .modelProfileCode(config.getProfileCode())
                    .modelName(config.getChatModel())
                    .promptVersion(promptVersion)
                    .inputTokens(tokenEstimator.estimate(systemPrompt) + tokenEstimator.estimate(userPrompt))
                    .outputTokens(tokenEstimator.estimate(raw))
                    .latencyMs(latency)
                    .build();
        } catch (BusinessException exception) {
            meterRegistry.counter("campus_ai_ops_model_fail_total", "stage", stage).increment();
            throw exception;
        } catch (RuntimeException exception) {
            meterRegistry.counter("campus_ai_ops_model_fail_total", "stage", stage).increment();
            OpsAiErrorCode code = "PLANNER".equals(stage)
                    ? OpsAiErrorCode.MODEL_PLAN_FAILED
                    : OpsAiErrorCode.MODEL_ANALYSIS_FAILED;
            throw new BusinessException(code, "运营AI模型调用失败，请稍后重试");
        }
    }
}
