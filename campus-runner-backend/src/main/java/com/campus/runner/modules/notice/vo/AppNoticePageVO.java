package com.campus.runner.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序公告分页 VO。
 */
@Data
public class AppNoticePageVO {

    private Long noticeId;

    private String noticeTitle;

    private Integer noticeType;

    private Integer topFlag;

    private LocalDateTime publishTime;
}