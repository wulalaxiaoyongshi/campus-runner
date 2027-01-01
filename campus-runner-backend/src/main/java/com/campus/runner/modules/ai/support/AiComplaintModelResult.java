package com.campus.runner.modules.ai.support;

import com.campus.runner.modules.ai.vo.AiComplaintTimelineItemVO;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AiComplaintModelResult {
    private String summary;
    private Integer suggestedComplaintType;
    private List<String> keyIssues;
    private List<AiComplaintTimelineItemVO> timeline;
    private List<String> missingEvidence;
    private List<String> riskSignals;
    private String suggestedText;
    private List<String> recommendedActions;
    private BigDecimal confidence;
    private String disclaimer;
}
