package com.campus.runner.modules.realtime.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 发送聊天消息请求。
 *
 * 支持 REST 发送，也支持 WebSocket CHAT.SEND 复用该结构。
 */
@Data
public class ChatMessageSendRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 客户端消息 ID。
     *
     * 前端本地生成，用来去重。
     */
    @NotBlank(message = "clientMessageId不能为空")
    @Size(max = 128, message = "clientMessageId长度不能超过128位")
    private String clientMessageId;

    /**
     * TEXT / IMAGE / FILE / LOCATION / ORDER_CARD
     */
    @NotBlank(message = "messageType不能为空")
    @Size(max = 32, message = "messageType长度不能超过32位")
    private String messageType;

    @Size(max = 2000, message = "消息内容不能超过2000位")
    private String content;

    private Long fileId;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    @Size(max = 255, message = "位置名称不能超过255位")
    private String locationName;

    /**
     * 扩展 JSON 字符串。
     */
    @Size(max = 2000, message = "扩展信息不能超过2000位")
    private String extraJson;
}