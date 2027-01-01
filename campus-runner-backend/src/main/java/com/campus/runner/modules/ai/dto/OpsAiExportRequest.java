package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class OpsAiExportRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64位")
    private String requestId;

    @NotBlank(message = "format不能为空")
    @Pattern(
            regexp = "^(CSV|XLSX|PDF)$",
            message = "format仅支持CSV、XLSX或PDF"
    )
    private String format;

    private Boolean includeChart = Boolean.TRUE;
}
