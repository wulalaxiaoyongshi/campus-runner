package com.campus.runner.modules.ai.vo;

import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiCustomerChatResponseVO {

    private AiCustomerMessageVO userMessage;
    private AiCustomerMessageVO assistantMessage;
    private List<String> suggestedQuestions;
    private Boolean handoffRecommended;
}
