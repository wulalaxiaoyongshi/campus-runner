package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class AiOrderGeoPoint {
    @NotNull @DecimalMin("-180") @DecimalMax("180")
    private BigDecimal longitude;
    @NotNull @DecimalMin("-90") @DecimalMax("90")
    private BigDecimal latitude;
    @DecimalMin("0")
    private BigDecimal accuracyMeters;
    @Pattern(regexp = "^(GCJ02|WGS84)$")
    private String coordinateSystem;
}
