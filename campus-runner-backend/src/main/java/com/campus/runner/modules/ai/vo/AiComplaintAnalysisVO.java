package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiComplaintAnalysisVO {
    private Long analysisId;
    private Long orderId;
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
    private LocalDateTime createTime;
}
