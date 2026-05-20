package com.campus.runner.modules.user.vo;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 后台用户详情 VO。
 */
@Data
@Builder
public class AdminUserDetailVO {

    /**
     * 用户基础信息。
     */
    private UserInfo userInfo;

    /**
     * 最近一次跑腿员申请信息。
     */
    private RunnerApplicationInfo runnerApplication;

    /**
     * 钱包账户信息。
     */
    private WalletInfo wallet;

    /**
     * 用户基础信息。
     */
    @Data
    @Builder
    public static class UserInfo {

        private Long userId;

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

        private String remark;

        private LocalDateTime createTime;

        private LocalDateTime updateTime;
    }

    /**
     * 跑腿员申请信息。
     */
    @Data
    @Builder
    public static class RunnerApplicationInfo {

        private Long applicationId;

        private String applicationNo;

        private Long userId;

        private String realName;

        private String phone;

        private String studentNo;

        private String college;

        private Long dormLocationId;

        private String dormLocationName;

        private Long studentCardFileId;

        /**
         * 审核状态：
         * 0待审核，1审核通过，2审核拒绝，3已撤销。
         */
        private Integer auditStatus;

        private Long auditUser;

        private LocalDateTime auditTime;

        private String rejectReason;

        private LocalDateTime createTime;
    }

    /**
     * 钱包信息。
     */
    @Data
    @Builder
    public static class WalletInfo {

        private Long walletId;

        private String accountNo;

        private Long userId;

        private BigDecimal availableBalance;

        private BigDecimal frozenBalance;

        private BigDecimal totalIncome;

        private BigDecimal totalWithdraw;

        /**
         * 钱包状态：0禁用，1正常，2冻结。
         */
        private Integer accountStatus;

        private LocalDateTime createTime;
    }
}