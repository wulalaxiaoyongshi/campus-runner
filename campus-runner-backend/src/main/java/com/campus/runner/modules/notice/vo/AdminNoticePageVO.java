package com.campus.runner.modules.notice.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台公告分页 VO。
 */
@Data
public class AdminNoticePageVO {

    private Long noticeId;

    private Long schoolId;

    private Long campusId;

    private String noticeTitle;

    private Integer noticeType;

    private Integer noticeStatus;

    private Integer topFlag;

    private String noticeContent;

    private LocalDateTime publishTime;

    private LocalDateTime offlineTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}