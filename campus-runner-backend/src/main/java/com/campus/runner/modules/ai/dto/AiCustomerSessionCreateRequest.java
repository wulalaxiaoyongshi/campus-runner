package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiCustomerSessionCreateRequest {

    @Size(max = 100, message = "标题不能超过100个字符")
    private String title;

    @Positive(message = "订单ID必须大于0")
    private Long orderId;

    @NotBlank(message = "入口场景不能为空")
    private String entryScene;
}
