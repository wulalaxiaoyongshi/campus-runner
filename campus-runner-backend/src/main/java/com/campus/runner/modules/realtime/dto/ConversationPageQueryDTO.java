package com.campus.runner.modules.realtime.dto;

import lombok.Data;

/**
 * App 端会话分页查询。
 */
@Data
public class ConversationPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private String conversationStatus;

    private Long orderId;

    private String orderNo;

    /**
     * 关键字：会话标题、订单号、最后消息预览。
     */
    private String keyword;
}