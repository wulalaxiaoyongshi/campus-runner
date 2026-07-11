package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 风险名单 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskBlacklistVO {

    private Long id;

    private Long schoolId;

    private Long campusId;

    private String blacklistNo;

    private Integer subjectType;

    private String subjectTypeName;

    private Long subjectId;

    private String subjectValue;

    private Long userId;

    private Long runnerId;

    private String deviceFingerprint;

    private String phone;

    private Integer blacklistLevel;

    private String blacklistLevelName;

    private Integer blacklistStatus;

    private String blacklistStatusName;

    private String reasonType;

    private String reasonText;

    private Integer sourceType;

    private String sourceTypeName;

    private Long sourceCaseId;

    private Long sourceEventId;

    private LocalDateTime effectiveTime;

    private LocalDateTime expireTime;

    private Long removeUser;

    private LocalDateTime removeTime;

    private String removeReason;

    private String activeKey;

    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}