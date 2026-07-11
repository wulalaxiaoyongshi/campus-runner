package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 会话已读请求。
 */
@Data
public class ConversationReadRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    @NotNull(message = "lastReadMessageId不能为空")
    private Long lastReadMessageId;
}