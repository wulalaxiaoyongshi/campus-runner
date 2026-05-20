package com.campus.runner.modules.auth.vo;

import lombok.Builder;
import lombok.Data;

/**
 * 小程序登录返回 VO。
 */
@Data
@Builder
public class AppLoginVO {

    /**
     * Sa-Token 生成的小程序端 token。
     */
    private String token;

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
     * 头像。
     */
    private String avatarUrl;

    /**
     * 性别：0未知，1男，2女。
     */
    private Integer gender;

    /**
     * 用户状态：0禁用，1正常。
     */
    private Integer userStatus;

    /**
     * 跑腿员状态：0未申请，1审核中，2已认证，3已拒绝，4已冻结。
     */
    private Integer runnerStatus;

    /**
     * 钱包 ID。
     */
    private Long walletId;

    /**
     * 钱包账户编号。
     */
    private String walletAccountNo;
}