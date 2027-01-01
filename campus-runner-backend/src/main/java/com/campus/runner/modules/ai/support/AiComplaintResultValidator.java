package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.enums.AiComplaintRecommendedActionEnum;
import com.campus.runner.modules.order.enums.ComplaintTypeEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AiComplaintResultValidator {

    private final AiProperties aiProperties;

    public AiComplaintModelResult validate(AiComplaintModelResult result) {
        if (result == null) {
            invalid("模型返回结果为空");
        }
        if (!StringUtils.hasText(result.getSummary())) {
            invalid("summary不能为空");
        }
        if (!StringUtils.hasText(result.getSuggestedText())) {
            invalid("suggestedText不能为空");
        }
        if (result.getConfidence() == null) {
            invalid("confidence不能为空");
        }
        if (result.getSuggestedComplaintType() == null
                || !ComplaintTypeEnum.isValid(result.getSuggestedComplaintType())) {
            invalid("suggestedComplaintType必须是1至7之间的有效投诉类型");
        }
        if (result.getConfidence().compareTo(BigDecimal.ZERO) < 0
                || result.getConfidence().compareTo(BigDecimal.ONE) > 0) {
            invalid("confidence必须在0到1之间");
        }
        result.setKeyIssues(safe("keyIssues", result.getKeyIssues(),
                aiProperties.getComplaintAnalysis().getMaxKeyIssues()));
        result.setMissingEvidence(safe("missingEvidence", result.getMissingEvidence(),
                aiProperties.getComplaintAnalysis().getMaxMissingEvidence()));
        result.setRiskSignals(safe("riskSignals", result.getRiskSignals(),
                aiProperties.getComplaintAnalysis().getMaxRiskSignals()));
        result.setRecommendedActions(safe("recommendedActions", result.getRecommendedActions(),
                aiProperties.getComplaintAnalysis().getMaxRecommendedActions()));
        String invalidAction = result.getRecommendedActions().stream()
                .filter(action -> !AiComplaintRecommendedActionEnum.isAllowed(action))
                .findFirst()
                .orElse(null);
        if (invalidAction != null) {
            invalid("recommendedActions包含非法值：" + invalidAction);
        }
        if (result.getTimeline() == null) {
            result.setTimeline(Collections.emptyList());
        }
        if (result.getTimeline().size() > aiProperties.getComplaintAnalysis().getMaxTimelineItems()) {
            invalid("timeline数量不能超过" + aiProperties.getComplaintAnalysis().getMaxTimelineItems());
        }
        result.setDisclaimer(aiProperties.getComplaintAnalysis().getDisclaimer());
        return result;
    }

    private List<String> safe(String fieldName, List<String> values, Integer max) {
        List<String> result = values == null ? Collections.emptyList() : values.stream()
                .filter(StringUtils::hasText).map(String::trim).distinct().toList();
        if (result.size() > max) {
            invalid(fieldName + "数量不能超过" + max);
        }
        return result;
    }

    private void invalid(String reason) {
        throw new BusinessException(
                ErrorCodeEnum.AI_COMPLAINT_MODEL_RESULT_INVALID,
                "投诉AI分析结果无效：" + reason);
    }
}
