package com.campus.runner.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台公告详情 VO。
 */
@Data
public class AdminNoticeDetailVO {

    private Long noticeId;

    private Long schoolId;

    private Long campusId;

    private String noticeTitle;

    private String noticeContent;

    private Integer noticeType;

    private Integer noticeStatus;

    private Integer topFlag;

    private LocalDateTime publishTime;

    private LocalDateTime offlineTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}