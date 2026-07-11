package com.campus.runner.modules.risk.cache;

import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * P09 风控 Redis Key 构造器。
 *
 * 统一管理 Redis Key，避免业务代码里散落魔法字符串。
 */
@Component
public class RiskRedisKeyBuilder {

    private static final String PREFIX = "RISK:";

    private static final DateTimeFormatter DAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd");

    /**
     * 全部启用风控规则缓存。
     *
     * RISK:RULES:ACTIVE:{schoolId}:{campusId}
     */
    public String activeRulesKey(
            Long schoolId,
            Long campusId) {

        return PREFIX
                + "RULES:ACTIVE:"
                + schoolId
                + ":"
                + campusId;
    }

    /**
     * 按触发事件类型缓存启用规则。
     *
     * RISK:RULES:TRIGGER:{schoolId}:{campusId}:{triggerEventType}
     */
    public String activeRulesByTriggerKey(
            Long schoolId,
            Long campusId,
            String triggerEventType) {

        return PREFIX
                + "RULES:TRIGGER:"
                + schoolId
                + ":"
                + campusId
                + ":"
                + triggerEventType;
    }

    /**
     * 生效风险名单缓存。
     *
     * activeKey 示例：
     * USER:1001
     * RUNNER:2001
     * DEVICE:abcdef
     * PHONE:13800138000
     *
     * Redis Key：
     * RISK:BLACKLIST:ACTIVE:{activeKey}
     */
    public String activeBlacklistKey(
            String activeKey) {

        return PREFIX
                + "BLACKLIST:ACTIVE:"
                + activeKey;
    }

    /**
     * 用户最新设备上下文缓存。
     *
     * RISK:DEVICE:CTX:USER:{userId}
     */
    public String latestDeviceContextByUserKey(
            Long userId) {

        return PREFIX
                + "DEVICE:CTX:USER:"
                + userId;
    }

    /**
     * 设备指纹最新上下文缓存。
     *
     * RISK:DEVICE:CTX:FP:{deviceFingerprint}
     */
    public String latestDeviceContextByFingerprintKey(
            String deviceFingerprint) {

        return PREFIX
                + "DEVICE:CTX:FP:"
                + deviceFingerprint;
    }

    /**
     * 设备上下文上报限频锁。
     *
     * RISK:DEVICE:REPORT_LOCK:{userId}:{deviceFingerprint}
     */
    public String deviceContextReportLockKey(
            Long userId,
            String deviceFingerprint) {

        return PREFIX
                + "DEVICE:REPORT_LOCK:"
                + userId
                + ":"
                + deviceFingerprint;
    }

    /**
     * 申诉提交防重复锁。
     *
     * targetKey 示例：
     * CASE:1001
     * EVENT:2001
     *
     * Redis Key：
     * RISK:APPEAL:LOCK:{userId}:{targetKey}
     */
    public String appealLockKey(
            Long userId,
            String targetKey) {

        return PREFIX
                + "APPEAL:LOCK:"
                + userId
                + ":"
                + targetKey;
    }

    /**
     * 风控统计缓存。
     *
     * RISK:STATISTICS:{schoolId}:{campusId}:{hash}
     */
    public String statisticsKey(
            Long schoolId,
            Long campusId,
            String queryHash) {

        return PREFIX
                + "STATISTICS:"
                + schoolId
                + ":"
                + campusId
                + ":"
                + queryHash;
    }

    /**
     * 风控规则每日命中计数。
     *
     * RISK:RULE:HIT:{ruleId}:{yyyyMMdd}
     */
    public String ruleHitCountKey(
            Long ruleId,
            LocalDate date) {

        LocalDate safeDate =
                date == null
                        ? LocalDate.now()
                        : date;

        return PREFIX
                + "RULE:HIT:"
                + ruleId
                + ":"
                + safeDate.format(DAY_FORMATTER);
    }

    /**
     * 构造风险名单 activeKey。
     */
    public String buildBlacklistActiveKey(
            Integer subjectType,
            String subjectValue) {

        if (subjectType == null || subjectValue == null) {
            return null;
        }

        return switch (subjectType) {
            case 1 -> "USER:" + subjectValue;
            case 2 -> "RUNNER:" + subjectValue;
            case 3 -> "DEVICE:" + subjectValue;
            case 4 -> "PHONE:" + subjectValue;
            default -> null;
        };
    }

    /**
     * 构造申诉目标 Key。
     */
    public String buildAppealTargetKey(
            Long riskCaseId,
            Long riskEventId) {

        if (riskCaseId != null && riskCaseId > 0) {
            return "CASE:" + riskCaseId;
        }

        if (riskEventId != null && riskEventId > 0) {
            return "EVENT:" + riskEventId;
        }

        return "UNKNOWN";
    }
}