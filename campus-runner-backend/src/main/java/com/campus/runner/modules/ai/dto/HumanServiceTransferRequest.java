package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class HumanServiceTransferRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotNull(message = "目标管理员不能为空")
    @Positive(message = "目标管理员ID必须大于0")
    private Long targetAgentAdminId;

    @NotBlank(message = "转派原因不能为空")
    @Size(max = 500, message = "转派原因不能超过500个字符")
    private String reason;

    @NotNull(message = "version不能为空")
    @Min(value = 0, message = "version不能小于0")
    private Integer version;
}
