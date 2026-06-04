package com.campus.runner.modules.runner.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序我的跑腿员申请状态。
 */
@Data
public class AppRunnerApplicationStatusVO {

    private Integer runnerStatus;

    private Long applicationId;

    private String applicationNo;

    private Integer auditStatus;

    private String realName;

    private String phone;

    private String studentNo;

    private String college;

    private Long dormLocationId;

    private String dormLocationName;

    private Long studentCardFileId;

    private String studentCardPreviewUrl;

    private Long auditUser;

    private LocalDateTime auditTime;

    private String rejectReason;

    private LocalDateTime createTime;
}