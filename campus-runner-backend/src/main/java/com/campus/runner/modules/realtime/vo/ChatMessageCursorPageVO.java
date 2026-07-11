package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 聊天消息游标分页 VO。
 */
@Data
@Builder
public class ChatMessageCursorPageVO {

    private List<ChatMessageVO> records;

    private Long pageSize;

    private Long nextCursorMessageId;

    private Long prevCursorMessageId;

    private Boolean hasMore;
}