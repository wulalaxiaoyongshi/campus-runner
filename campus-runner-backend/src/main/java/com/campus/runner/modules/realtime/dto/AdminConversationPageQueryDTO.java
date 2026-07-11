package com.campus.runner.modules.realtime.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * Admin 端实时会话分页查询。
 */
@Data
public class AdminConversationPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private Long schoolId;

    private Long campusId;

    private String conversationNo;

    private String conversationType;

    private String conversationStatus;

    private Long orderId;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private Long assigneeAdminId;

    private String keyword;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastMessageBeginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastMessageEndTime;
}