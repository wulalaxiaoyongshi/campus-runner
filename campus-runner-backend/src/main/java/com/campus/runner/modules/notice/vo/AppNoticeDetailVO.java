package com.campus.runner.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序公告详情 VO。
 */
@Data
public class AppNoticeDetailVO {

    private Long noticeId;

    private String noticeTitle;

    private String noticeContent;

    private Integer noticeType;

    private Integer topFlag;

    private LocalDateTime publishTime;
}