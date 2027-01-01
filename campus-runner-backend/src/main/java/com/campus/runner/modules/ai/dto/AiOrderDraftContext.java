package com.campus.runner.modules.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiOrderDraftContext {
    @Positive
    private Long currentCampusId;
    @Size(max = 32)
    private String defaultContactName;
    @Size(max = 32)
    @Pattern(regexp = "^1[3-9]\\d{9}$")
    private String defaultContactPhone;
    @Valid
    private AiOrderGeoPoint currentLocation;
}
