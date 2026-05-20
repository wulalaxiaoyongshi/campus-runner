package com.campus.runner.modules.user.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台用户分页 VO。
 */
@Data
public class AdminUserPageVO {

    /**
     * 用户 ID。
     */
    private Long userId;

    private Long schoolId;

    private Long campusId;

    private String nickname;

    private String avatarUrl;

    private String phone;

    private String realName;

    private String studentNo;

    private String college;

    /**
     * 性别：0未知，1男，2女。
     */
    private Integer gender;

    /**
     * 用户状态：0禁用，1正常。
     */
    private Integer userStatus;

    /**
     * 跑腿员状态：0未申请，1审核中，2已认证，3拒绝，4冻结。
     */
    private Integer runnerStatus;

    private LocalDateTime lastLoginTime;

    private String lastLoginIp;

    private LocalDateTime createTime;
}