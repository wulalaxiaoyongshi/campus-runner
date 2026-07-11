package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 撤回消息请求。
 */
@Data
public class ChatMessageRecallRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @Size(max = 500, message = "撤回原因不能超过500位")
    private String recallReason;
}