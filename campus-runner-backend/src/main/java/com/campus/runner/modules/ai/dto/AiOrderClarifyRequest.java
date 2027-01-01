package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Map;

@Data
public class AiOrderClarifyRequest {
    @NotBlank @Size(min = 8, max = 64)
    private String requestId;
    @NotBlank @Size(max = 1000)
    private String answer;
    private Map<String, Object> slotOverrides;
    @NotNull @PositiveOrZero
    private Long version;
}
