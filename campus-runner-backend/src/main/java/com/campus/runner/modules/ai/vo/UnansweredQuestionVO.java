package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnansweredQuestionVO {

    private Long questionId;
    private String normalizedQuestion;
    private String sampleQuestion;
    private Long occurrenceCount;
    private LocalDateTime lastOccurredAt;
    private String reason;
    private String suggestedAction;
}
