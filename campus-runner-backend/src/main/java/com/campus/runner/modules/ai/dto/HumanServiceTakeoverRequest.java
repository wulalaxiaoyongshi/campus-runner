package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HumanServiceTakeoverRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotNull(message = "version不能为空")
    @Min(value = 0, message = "version不能小于0")
    private Integer version;
}
