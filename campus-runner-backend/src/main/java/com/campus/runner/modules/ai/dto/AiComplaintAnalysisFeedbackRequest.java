package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员反馈投诉 AI 分析质量。
 */
@Data
public class AiComplaintAnalysisFeedbackRequest {

    @NotBlank(message = "feedbackType不能为空")
    @Size(
            max = 32,
            message = "feedbackType长度不能超过32位"
    )
    private String feedbackType;

    @Size(
            max = 1000,
            message = "反馈备注长度不能超过1000位"
    )
    private String comment;
}