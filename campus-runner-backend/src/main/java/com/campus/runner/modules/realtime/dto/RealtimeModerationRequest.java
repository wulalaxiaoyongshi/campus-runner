package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台实时会话处置请求。
 */
@Data
public class RealtimeModerationRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * MUTE / UNMUTE / CLOSE / HIDE_MESSAGE / RESTORE_MESSAGE / WARN
     */
    @NotBlank(message = "moderationType不能为空")
    @Size(max = 32, message = "moderationType长度不能超过32位")
    private String moderationType;

    /**
     * 如果处置消息，则传 messageId。
     */
    private Long messageId;

    @NotBlank(message = "处置原因不能为空")
    @Size(max = 500, message = "处置原因不能超过500位")
    private String reason;
}