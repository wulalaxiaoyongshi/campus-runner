package com.campus.runner.modules.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiOrderDraftParseRequest {
    @NotBlank @Size(min = 8, max = 64)
    private String requestId;
    @NotBlank @Size(min = 2, max = 2000)
    private String text;
    @Valid
    private AiOrderDraftContext context;
}
