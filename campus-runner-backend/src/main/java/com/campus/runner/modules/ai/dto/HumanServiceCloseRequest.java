package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HumanServiceCloseRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotBlank(message = "解决类型不能为空")
    private String resolutionCode;

    @NotBlank(message = "处理结果不能为空")
    @Size(max = 1000, message = "处理结果不能超过1000个字符")
    private String resolution;

    @NotNull(message = "version不能为空")
    @Min(value = 0, message = "version不能小于0")
    private Integer version;
}
