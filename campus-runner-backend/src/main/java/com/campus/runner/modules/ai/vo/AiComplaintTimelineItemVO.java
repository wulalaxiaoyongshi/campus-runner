package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiComplaintTimelineItemVO {
    private String eventType;
    private String title;
    private String content;
    private OperatorSummaryVO operator;
    private LocalDateTime occurredAt;
}
