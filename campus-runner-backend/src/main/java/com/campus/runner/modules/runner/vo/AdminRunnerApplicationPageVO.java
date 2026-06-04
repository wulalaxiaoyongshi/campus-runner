package com.campus.runner.modules.runner.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台跑腿员申请分页 VO。
 */
@Data
public class AdminRunnerApplicationPageVO {

    private Long applicationId;

    private Long schoolId;

    private Long campusId;

    private String applicationNo;

    private Long userId;

    private String realName;

    private String phone;

    private String studentNo;

    private String college;

    private String dormLocationName;

    private Integer auditStatus;

    private Long auditUser;

    private LocalDateTime auditTime;

    private String rejectReason;

    private LocalDateTime createTime;
}