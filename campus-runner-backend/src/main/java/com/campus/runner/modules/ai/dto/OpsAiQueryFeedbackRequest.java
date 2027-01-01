package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OpsAiQueryFeedbackRequest {

    @NotBlank(message = "feedbackType不能为空")
    @Pattern(
            regexp = "^(HELPFUL|NOT_HELPFUL|INCORRECT_DATA|WRONG_INTERPRETATION)$",
            message = "feedbackType不合法"
    )
    private String feedbackType;

    @Size(max = 1000, message = "comment长度不能超过1000")
    private String comment;
}
