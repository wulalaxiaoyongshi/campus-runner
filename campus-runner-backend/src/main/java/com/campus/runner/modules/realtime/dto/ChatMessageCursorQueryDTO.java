package com.campus.runner.modules.realtime.dto;

import lombok.Data;

/**
 * 聊天消息游标分页查询。
 *
 * 用 cursorMessageId 而不是 pageNo，适合聊天记录无限上拉。
 */
@Data
public class ChatMessageCursorQueryDTO {

    /**
     * 游标消息 ID。
     *
     * 为空时查询最新一页。
     */
    private Long cursorMessageId;

    /**
     * BEFORE：查询游标之前的消息。
     * AFTER：查询游标之后的消息。
     */
    private String direction = "BEFORE";

    private Long pageSize = 20L;
}