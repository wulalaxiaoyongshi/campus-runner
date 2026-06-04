package com.campus.runner.modules.runner.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台跑腿员申请详情 VO。
 */
@Data
public class AdminRunnerApplicationDetailVO {

    private Long applicationId;

    private Long schoolId;

    private Long campusId;

    private String applicationNo;

    private Long userId;

    private String realName;

    private String phone;

    private String studentNo;

    private String college;

    private Long dormLocationId;

    private String dormLocationName;

    private Long studentCardFileId;

    private String studentCardPreviewUrl;

    private Integer auditStatus;

    private Long auditUser;

    private LocalDateTime auditTime;

    private String rejectReason;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}