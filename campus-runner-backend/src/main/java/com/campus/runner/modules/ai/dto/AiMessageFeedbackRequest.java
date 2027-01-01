package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiMessageFeedbackRequest {

    @NotBlank(message = "反馈类型不能为空")
    private String feedbackType;

    @Size(max = 500, message = "反馈原因不能超过500个字符")
    private String reason;
}
