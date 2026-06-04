package com.campus.runner.modules.runner.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台跑腿员列表 VO。
 */
@Data
public class AdminRunnerPageVO {

    private Long runnerId;

    private Long schoolId;

    private Long campusId;

    private String nickname;

    private String avatarUrl;

    private String phone;

    private String realName;

    private String studentNo;

    private String college;

    private Integer gender;

    private Integer userStatus;

    private Integer runnerStatus;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private LocalDateTime createTime;
}