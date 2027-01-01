package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiHandoffRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotBlank(message = "转人工原因不能为空")
    private String reason;

    @Size(max = 1000, message = "描述不能超过1000个字符")
    private String description;
}
