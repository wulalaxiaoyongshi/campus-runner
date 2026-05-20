package com.campus.runner.modules.user.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 小程序当前用户信息 VO。
 *
 * 注意：
 * 1. 不返回 openid。
 * 2. 不返回 unionid。
 * 3. 不返回 deleted。
 * 4. 不返回 createUser、updateUser。
 */
@Data
@Builder
public class AppUserMeVO {

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 昵称。
     */
    private String nickname;

    /**
     * 头像 URL。
     */
    private String avatarUrl;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 真实姓名。
     */
    private String realName;

    /**
     * 学号。
     */
    private String studentNo;

    /**
     * 学院。
     */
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

    /**
     * 最近登录时间。
     */
    private LocalDateTime lastLoginTime;
}