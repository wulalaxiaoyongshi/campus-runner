package com.campus.runner.modules.ai.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiComplaintResultValidatorTest {

    private final AiComplaintResultValidator validator = new AiComplaintResultValidator(new AiProperties());

    @Test
    void acceptsWhitelistedAdvisoryActions() {
        AiComplaintModelResult result = validResult();
        result.setRecommendedActions(List.of("REQUEST_RUNNER_PROOF", "MANUAL_REVIEW"));

        AiComplaintModelResult validated = validator.validate(result);

        assertEquals("AI 分析仅供辅助，不代表最终处理结论。", validated.getDisclaimer());
    }

    @Test
    void rejectsAutomaticHighRiskAction() {
        AiComplaintModelResult result = validResult();
        result.setRecommendedActions(List.of("AUTO_REFUND"));

        BusinessException exception = assertThrows(
                BusinessException.class, () -> validator.validate(result));

        assertTrue(exception.getMessage().contains("recommendedActions包含非法值：AUTO_REFUND"));
    }

    @Test
    void rejectsOutOfRangeConfidence() {
        AiComplaintModelResult result = validResult();
        result.setConfidence(new BigDecimal("1.1"));

        BusinessException exception = assertThrows(
                BusinessException.class, () -> validator.validate(result));

        assertTrue(exception.getMessage().contains("confidence必须在0到1之间"));
    }

    private AiComplaintModelResult validResult() {
        AiComplaintModelResult result = new AiComplaintModelResult();
        result.setSummary("送达事实存在争议");
        result.setSuggestedComplaintType(1);
        result.setSuggestedText("请平台核实送达凭证。");
        result.setConfidence(new BigDecimal("0.8"));
        result.setKeyIssues(List.of("送达争议"));
        result.setMissingEvidence(List.of());
        result.setRiskSignals(List.of());
        result.setRecommendedActions(List.of("MANUAL_REVIEW"));
        result.setTimeline(List.of());
        return result;
    }
}
