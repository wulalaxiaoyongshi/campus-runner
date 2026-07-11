package com.campus.runner.modules.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
import com.campus.runner.modules.risk.cache.RiskCacheService;
import com.campus.runner.modules.risk.entity.RiskCase;
import com.campus.runner.modules.risk.entity.RiskCaseLog;
import com.campus.runner.modules.risk.entity.RiskEvent;
import com.campus.runner.modules.risk.entity.RiskRule;
import com.campus.runner.modules.risk.enums.*;
import com.campus.runner.modules.risk.mapper.*;
import com.campus.runner.modules.risk.mq.message.RiskAnalyzeMessage;
import com.campus.runner.modules.risk.service.RiskAsyncAnalyzeService;
import com.campus.runner.modules.risk.support.RiskNoGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * P09 风控异步分析实现。
 *
 * 第一版重点实现 4 类规则：
 *
 * 1. DEVICE_MULTI_ACCOUNT
 *    同设备多账号。
 *
 * 2. ORDER_CANCEL_FREQUENT
 *    用户频繁取消订单。
 *
 * 3. PAYMENT_REFUND_ABNORMAL
 *    短期退款异常。
 *
 * 4. COMPLAINT_FREQUENT
 *    投诉频率异常。
 *
 * 注意：
 * 这里是 MQ 异步消费入口，必须做到：
 * 1. 可重复消费不重复生成事件；
 * 2. 命中规则才写 risk_event；
 * 3. 规则要求自动建案时写 risk_case；
 * 4. 所有写库动作在一个事务里完成。
 */
@Service
@RequiredArgsConstructor
public class RiskAsyncAnalyzeServiceImpl implements RiskAsyncAnalyzeService {

    private static final Long NOT_DELETED = 0L;

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Integer YES = 1;

    private static final Integer ORDER_STATUS_CANCELED = 7;

    private final RiskRuleMapper riskRuleMapper;

    private final RiskEventMapper riskEventMapper;

    private final RiskCaseMapper riskCaseMapper;

    private final RiskCaseLogMapper riskCaseLogMapper;

    private final RiskDeviceContextMapper riskDeviceContextMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final RefundRecordMapper refundRecordMapper;

    private final OrderComplaintMapper orderComplaintMapper;

    private final RiskCacheService riskCacheService;

    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void analyze(RiskAnalyzeMessage message) {

        normalizeMessage(message);
        validateMessage(message);

        List<RiskRule> rules =
                getActiveRules(
                        message.getSchoolId(),
                        message.getCampusId(),
                        message.getTriggerEventType()
                );

        if (rules == null || rules.isEmpty()) {
            return;
        }

        for (RiskRule rule : rules) {
            analyzeOneRule(
                    message,
                    rule
            );
        }
    }

    private void analyzeOneRule(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        if (rule == null
                || rule.getId() == null
                || isDeleted(rule.getDeleted())) {
            return;
        }

        RuleHitResult hitResult =
                evaluateRule(
                        message,
                        rule
                );

        if (!hitResult.hit()) {
            return;
        }

        String sourceUniqueKey =
                buildSourceUniqueKey(
                        message,
                        rule
                );

        RiskEvent existing =
                findExistingEvent(
                        rule,
                        sourceUniqueKey
                );

        if (existing != null) {
            return;
        }

        riskCacheService.incrementRuleHitCount(
                rule.getId()
        );

        RiskEvent event =
                createRiskEvent(
                        message,
                        rule,
                        hitResult,
                        sourceUniqueKey
                );

        if (YES.equals(rule.getAutoCreateCase())) {
            createRiskCaseIfNecessary(
                    event,
                    rule
            );
        }
    }

    // =========================================================
    // 规则读取：Redis 优先，MySQL 兜底
    // =========================================================

    private List<RiskRule> getActiveRules(
            Long schoolId,
            Long campusId,
            String triggerEventType) {

        List<RiskRule> cachedRules =
                riskCacheService.getActiveRulesByTriggerEventType(
                        schoolId,
                        campusId,
                        triggerEventType
                );

        if (cachedRules != null) {
            return cachedRules;
        }

        List<RiskRule> dbRules =
                riskRuleMapper.selectActiveRulesByTriggerEventType(
                        schoolId,
                        campusId,
                        triggerEventType
                );

        riskCacheService.putActiveRulesByTriggerEventType(
                schoolId,
                campusId,
                triggerEventType,
                dbRules
        );

        return dbRules;
    }

    // =========================================================
    // 规则判断
    // =========================================================

    private RuleHitResult evaluateRule(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        return switch (rule.getRuleCode()) {
            case "DEVICE_MULTI_ACCOUNT" ->
                    evaluateDeviceMultiAccount(
                            message,
                            rule
                    );

            case "ORDER_CANCEL_FREQUENT" ->
                    evaluateOrderCancelFrequent(
                            message,
                            rule
                    );

            case "PAYMENT_REFUND_ABNORMAL" ->
                    evaluateRefundAbnormal(
                            message,
                            rule
                    );

            case "COMPLAINT_FREQUENT" ->
                    evaluateComplaintFrequent(
                            message,
                            rule
                    );

            default ->
                    RuleHitResult.notHit(
                            "暂不支持该规则编码："
                                    + rule.getRuleCode()
                    );
        };
    }

    /**
     * 规则：同设备多账号。
     *
     * condition_json 示例：
     * {
     *   "windowHours": 24,
     *   "maxUserCount": 3
     * }
     */
    private RuleHitResult evaluateDeviceMultiAccount(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        if (!StringUtils.hasText(
                message.getDeviceFingerprint())) {
            return RuleHitResult.notHit(
                    "设备指纹为空"
            );
        }

        JsonNode condition =
                readJson(rule.getConditionJson());

        int windowHours =
                getInt(
                        condition,
                        "windowHours",
                        24
                );

        int maxUserCount =
                getInt(
                        condition,
                        "maxUserCount",
                        3
                );

        LocalDateTime beginTime =
                message.getOccurTime()
                        .minusHours(windowHours);

        Long userCount =
                riskDeviceContextMapper
                        .countDistinctUsersByDeviceFingerprint(
                                message.getDeviceFingerprint(),
                                beginTime
                        );

        boolean hit =
                userCount != null
                        && userCount >= maxUserCount;

        Map<String, Object> evidence =
                buildMap(
                        "windowHours",
                        windowHours,
                        "maxUserCount",
                        maxUserCount,
                        "actualUserCount",
                        userCount == null ? 0L : userCount,
                        "deviceFingerprint",
                        message.getDeviceFingerprint()
                );

        if (!hit) {
            return RuleHitResult.notHit(
                    "同设备账号数未达到阈值",
                    evidence
            );
        }

        return RuleHitResult.hit(
                "同一设备在"
                        + windowHours
                        + "小时内出现"
                        + userCount
                        + "个账号，达到风控阈值",
                evidence
        );
    }

    /**
     * 规则：用户频繁取消订单。
     *
     * condition_json 示例：
     * {
     *   "windowHours": 24,
     *   "maxCancelCount": 3
     * }
     */
    private RuleHitResult evaluateOrderCancelFrequent(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        if (message.getUserId() == null) {
            return RuleHitResult.notHit(
                    "用户ID为空"
            );
        }

        JsonNode condition =
                readJson(rule.getConditionJson());

        int windowHours =
                getInt(
                        condition,
                        "windowHours",
                        24
                );

        int maxCancelCount =
                getInt(
                        condition,
                        "maxCancelCount",
                        3
                );

        LocalDateTime beginTime =
                message.getOccurTime()
                        .minusHours(windowHours);

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getUserId,
                message.getUserId()
        );
        wrapper.eq(
                CampusOrder::getOrderStatus,
                ORDER_STATUS_CANCELED
        );
        wrapper.ge(
                CampusOrder::getCancelTime,
                beginTime
        );

        Long cancelCount =
                campusOrderMapper.selectCount(
                        wrapper
                );

        boolean hit =
                cancelCount != null
                        && cancelCount >= maxCancelCount;

        Map<String, Object> evidence =
                buildMap(
                        "windowHours",
                        windowHours,
                        "maxCancelCount",
                        maxCancelCount,
                        "actualCancelCount",
                        cancelCount == null ? 0L : cancelCount,
                        "userId",
                        message.getUserId()
                );

        if (!hit) {
            return RuleHitResult.notHit(
                    "取消次数未达到阈值",
                    evidence
            );
        }

        return RuleHitResult.hit(
                "用户"
                        + windowHours
                        + "小时内取消订单"
                        + cancelCount
                        + "次，达到风控阈值",
                evidence
        );
    }

    /**
     * 规则：退款频率异常。
     *
     * condition_json 示例：
     * {
     *   "windowDays": 7,
     *   "maxRefundCount": 3
     * }
     */
    private RuleHitResult evaluateRefundAbnormal(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        if (message.getUserId() == null) {
            return RuleHitResult.notHit(
                    "用户ID为空"
            );
        }

        JsonNode condition =
                readJson(rule.getConditionJson());

        int windowDays =
                getInt(
                        condition,
                        "windowDays",
                        7
                );

        int maxRefundCount =
                getInt(
                        condition,
                        "maxRefundCount",
                        3
                );

        LocalDateTime beginTime =
                message.getOccurTime()
                        .minusDays(windowDays);

        LambdaQueryWrapper<RefundRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RefundRecord::getUserId,
                message.getUserId()
        );
        wrapper.ge(
                RefundRecord::getCreateTime,
                beginTime
        );

        Long refundCount =
                refundRecordMapper.selectCount(
                        wrapper
                );

        boolean hit =
                refundCount != null
                        && refundCount >= maxRefundCount;

        Map<String, Object> evidence =
                buildMap(
                        "windowDays",
                        windowDays,
                        "maxRefundCount",
                        maxRefundCount,
                        "actualRefundCount",
                        refundCount == null ? 0L : refundCount,
                        "userId",
                        message.getUserId()
                );

        if (!hit) {
            return RuleHitResult.notHit(
                    "退款次数未达到阈值",
                    evidence
            );
        }

        return RuleHitResult.hit(
                "用户"
                        + windowDays
                        + "天内退款"
                        + refundCount
                        + "次，达到风控阈值",
                evidence
        );
    }

    /**
     * 规则：投诉频率异常。
     *
     * condition_json 示例：
     * {
     *   "windowDays": 7,
     *   "maxComplaintCount": 3
     * }
     */
    private RuleHitResult evaluateComplaintFrequent(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        if (message.getUserId() == null
                && message.getRunnerId() == null) {
            return RuleHitResult.notHit(
                    "用户ID和跑腿员ID均为空"
            );
        }

        JsonNode condition =
                readJson(rule.getConditionJson());

        int windowDays =
                getInt(
                        condition,
                        "windowDays",
                        7
                );

        int maxComplaintCount =
                getInt(
                        condition,
                        "maxComplaintCount",
                        3
                );

        LocalDateTime beginTime =
                message.getOccurTime()
                        .minusDays(windowDays);

        LambdaQueryWrapper<OrderComplaint> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.ge(
                OrderComplaint::getCreateTime,
                beginTime
        );

        wrapper.and(item -> {
            if (message.getUserId() != null) {
                item.eq(
                        OrderComplaint::getUserId,
                        message.getUserId()
                );
            }

            if (message.getRunnerId() != null) {
                item.or()
                        .eq(
                                OrderComplaint::getRunnerId,
                                message.getRunnerId()
                        );
            }
        });

        Long complaintCount =
                orderComplaintMapper.selectCount(
                        wrapper
                );

        boolean hit =
                complaintCount != null
                        && complaintCount >= maxComplaintCount;

        Map<String, Object> evidence =
                buildMap(
                        "windowDays",
                        windowDays,
                        "maxComplaintCount",
                        maxComplaintCount,
                        "actualComplaintCount",
                        complaintCount == null ? 0L : complaintCount,
                        "userId",
                        message.getUserId(),
                        "runnerId",
                        message.getRunnerId()
                );

        if (!hit) {
            return RuleHitResult.notHit(
                    "投诉次数未达到阈值",
                    evidence
            );
        }

        return RuleHitResult.hit(
                "短期投诉次数"
                        + complaintCount
                        + "次，达到风控阈值",
                evidence
        );
    }

    // =========================================================
    // 写 risk_event
    // =========================================================

    private RiskEvent createRiskEvent(
            RiskAnalyzeMessage message,
            RiskRule rule,
            RuleHitResult hitResult,
            String sourceUniqueKey) {

        LocalDateTime now =
                LocalDateTime.now();

        RiskEvent event =
                new RiskEvent();

        event.setSchoolId(
                message.getSchoolId()
        );
        event.setCampusId(
                message.getCampusId()
        );
        event.setEventNo(
                RiskNoGenerator.eventNo()
        );

        event.setEventType(
                message.getTriggerEventType()
        );
        event.setEventName(
                rule.getRuleName()
        );

        event.setSubjectType(
                resolveSubjectType(message)
        );

        event.setUserId(
                message.getUserId()
        );
        event.setRunnerId(
                message.getRunnerId()
        );
        event.setOrderId(
                message.getOrderId()
        );
        event.setOrderNo(
                message.getOrderNo()
        );
        event.setPaymentId(
                message.getPaymentId()
        );
        event.setRefundId(
                message.getRefundId()
        );
        event.setComplaintId(
                message.getComplaintId()
        );
        event.setDeviceFingerprint(
                message.getDeviceFingerprint()
        );
        event.setClientIp(
                message.getClientIp()
        );

        event.setRiskLevel(
                rule.getRiskLevel()
        );
        event.setRiskScore(
                rule.getRiskScore()
        );

        event.setRuleId(
                rule.getId()
        );
        event.setRuleCode(
                rule.getRuleCode()
        );
        event.setRuleName(
                rule.getRuleName()
        );

        event.setEventStatus(
                RiskEventStatusEnum
                        .PENDING
                        .getCode()
        );
        event.setCaseId(null);

        event.setEventContent(
                hitResult.message()
        );

        Map<String, Object> evidence =
                buildMap(
                        "sourceUniqueKey",
                        sourceUniqueKey,
                        "sourceType",
                        message.getSourceType(),
                        "triggerEventType",
                        message.getTriggerEventType(),
                        "deviceContextId",
                        message.getDeviceContextId(),
                        "ruleCode",
                        rule.getRuleCode(),
                        "ruleName",
                        rule.getRuleName(),
                        "hitMessage",
                        hitResult.message(),
                        "hitEvidence",
                        hitResult.evidence(),
                        "payloadJson",
                        message.getPayloadJson()
                );

        event.setEvidenceJson(
                toJson(evidence)
        );

        event.setOccurTime(
                message.getOccurTime()
        );
        event.setProcessTime(null);
        event.setVersion(0);
        event.setCreateUser(SYSTEM_OPERATOR_ID);
        event.setUpdateUser(SYSTEM_OPERATOR_ID);
        event.setDeleted(NOT_DELETED);

        int rows =
                riskEventMapper.insert(event);

        if (rows != 1
                || event.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_EVENT_CREATE_FAILED
            );
        }

        return event;
    }

    private RiskEvent findExistingEvent(
            RiskRule rule,
            String sourceUniqueKey) {

        LambdaQueryWrapper<RiskEvent> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RiskEvent::getRuleId,
                rule.getId()
        );

        wrapper.like(
                RiskEvent::getEvidenceJson,
                sourceUniqueKey
        );

        wrapper.eq(
                RiskEvent::getDeleted,
                NOT_DELETED
        );

        wrapper.last("LIMIT 1");

        return riskEventMapper.selectOne(
                wrapper
        );
    }

    // =========================================================
    // 自动创建 risk_case
    // =========================================================

    private void createRiskCaseIfNecessary(
            RiskEvent event,
            RiskRule rule) {

        RiskCase existingCase =
                riskCaseMapper.selectBySourceEventId(
                        event.getId()
                );

        if (existingCase != null
                && !isDeleted(existingCase.getDeleted())) {
            return;
        }

        LocalDateTime now =
                LocalDateTime.now();

        RiskCase riskCase =
                new RiskCase();

        riskCase.setSchoolId(
                event.getSchoolId()
        );
        riskCase.setCampusId(
                event.getCampusId()
        );

        riskCase.setCaseNo(
                RiskNoGenerator.caseNo()
        );

        riskCase.setSourceEventId(
                event.getId()
        );
        riskCase.setSourceEventNo(
                event.getEventNo()
        );

        riskCase.setSubjectType(
                event.getSubjectType()
        );
        riskCase.setUserId(
                event.getUserId()
        );
        riskCase.setRunnerId(
                event.getRunnerId()
        );
        riskCase.setOrderId(
                event.getOrderId()
        );
        riskCase.setOrderNo(
                event.getOrderNo()
        );
        riskCase.setDeviceFingerprint(
                event.getDeviceFingerprint()
        );

        riskCase.setCaseTitle(
                resolveCaseTitle(
                        rule,
                        event
                )
        );

        riskCase.setCaseDesc(
                event.getEventContent()
        );

        riskCase.setRiskLevel(
                event.getRiskLevel()
        );
        riskCase.setRiskScore(
                event.getRiskScore()
        );

        riskCase.setCasePriority(
                rule.getCasePriority() == null
                        ? RiskCasePriorityEnum.MEDIUM.getCode()
                        : rule.getCasePriority()
        );

        riskCase.setCaseStatus(
                RiskCaseStatusEnum
                        .WAIT_ASSIGN
                        .getCode()
        );

        riskCase.setAssignedAdminId(null);
        riskCase.setAssignedTime(null);
        riskCase.setHandleAdminId(null);
        riskCase.setHandleTime(null);
        riskCase.setHandleAction(null);
        riskCase.setHandleResult(null);

        riskCase.setVersion(0);
        riskCase.setCreateUser(SYSTEM_OPERATOR_ID);
        riskCase.setUpdateUser(SYSTEM_OPERATOR_ID);
        riskCase.setDeleted(NOT_DELETED);

        int rows =
                riskCaseMapper.insert(
                        riskCase
                );

        if (rows != 1
                || riskCase.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风控案件创建失败"
            );
        }

        markEventCaseCreated(
                event,
                riskCase,
                now
        );

        saveCaseCreateLog(
                riskCase,
                event
        );
    }

    private void markEventCaseCreated(
            RiskEvent event,
            RiskCase riskCase,
            LocalDateTime now) {

        LambdaUpdateWrapper<RiskEvent> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskEvent::getId,
                event.getId()
        );
        wrapper.eq(
                RiskEvent::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskEvent::getEventStatus,
                RiskEventStatusEnum
                        .CASE_CREATED
                        .getCode()
        );
        wrapper.set(
                RiskEvent::getCaseId,
                riskCase.getId()
        );
        wrapper.set(
                RiskEvent::getProcessTime,
                now
        );
        wrapper.set(
                RiskEvent::getUpdateTime,
                now
        );
        wrapper.set(
                RiskEvent::getUpdateUser,
                SYSTEM_OPERATOR_ID
        );
        wrapper.setSql(
                "version = version + 1"
        );

        riskEventMapper.update(
                null,
                wrapper
        );
    }

    private void saveCaseCreateLog(
            RiskCase riskCase,
            RiskEvent event) {

        RiskCaseLog log =
                new RiskCaseLog();

        log.setSchoolId(
                riskCase.getSchoolId()
        );
        log.setCampusId(
                riskCase.getCampusId()
        );
        log.setCaseId(
                riskCase.getId()
        );
        log.setCaseNo(
                riskCase.getCaseNo()
        );

        log.setActionType(
                RiskCaseLogActionTypeEnum
                        .CREATE
                        .getCode()
        );

        log.setFromStatus(null);
        log.setToStatus(
                riskCase.getCaseStatus()
        );

        log.setOperatorType(
                RiskOperatorTypeEnum
                        .SYSTEM
                        .getCode()
        );
        log.setOperatorId(
                SYSTEM_OPERATOR_ID
        );

        log.setActionDesc(
                "系统根据风险事件自动创建风控案件"
        );

        log.setActionDetail(
                toJson(
                        buildMap(
                                "eventId",
                                event.getId(),
                                "eventNo",
                                event.getEventNo(),
                                "ruleCode",
                                event.getRuleCode(),
                                "riskScore",
                                event.getRiskScore()
                        )
                )
        );

        log.setCreateUser(SYSTEM_OPERATOR_ID);
        log.setUpdateUser(SYSTEM_OPERATOR_ID);
        log.setDeleted(NOT_DELETED);

        int rows =
                riskCaseLogMapper.insert(log);

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_LOG_SAVE_FAILED
            );
        }
    }

    // =========================================================
    // 消息校验
    // =========================================================

    private void normalizeMessage(
            RiskAnalyzeMessage message) {

        if (message == null) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_ASYNC_MESSAGE_INVALID,
                    "风控分析消息不能为空"
            );
        }

        if (message.getSchoolId() == null) {
            message.setSchoolId(DEFAULT_SCHOOL_ID);
        }

        if (message.getCampusId() == null) {
            message.setCampusId(DEFAULT_CAMPUS_ID);
        }

        if (message.getOccurTime() == null) {
            message.setOccurTime(LocalDateTime.now());
        }

        message.setSourceType(
                trimToNull(message.getSourceType())
        );
        message.setTriggerEventType(
                trimToNull(message.getTriggerEventType())
        );
        message.setOrderNo(
                trimToNull(message.getOrderNo())
        );
        message.setDeviceFingerprint(
                trimToNull(message.getDeviceFingerprint())
        );
        message.setClientIp(
                trimToNull(message.getClientIp())
        );
        message.setPayloadJson(
                trimToNull(message.getPayloadJson())
        );
    }

    private void validateMessage(
            RiskAnalyzeMessage message) {

        if (!StringUtils.hasText(
                message.getSourceType())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_ASYNC_MESSAGE_INVALID,
                    "风控消息来源不能为空"
            );
        }

        if (!StringUtils.hasText(
                message.getTriggerEventType())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_ASYNC_MESSAGE_INVALID,
                    "风控触发事件类型不能为空"
            );
        }

        if (message.getSchoolId() <= 0
                || message.getCampusId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_ASYNC_MESSAGE_INVALID,
                    "学校或校区ID不合法"
            );
        }
    }

    // =========================================================
    // 小工具
    // =========================================================

    private String buildSourceUniqueKey(
            RiskAnalyzeMessage message,
            RiskRule rule) {

        String sourcePart;

        if (message.getDeviceContextId() != null) {
            sourcePart =
                    "DEVICE_CONTEXT:"
                            + message.getDeviceContextId();

        } else if (message.getRefundId() != null) {
            sourcePart =
                    "REFUND:"
                            + message.getRefundId();

        } else if (message.getPaymentId() != null) {
            sourcePart =
                    "PAYMENT:"
                            + message.getPaymentId();

        } else if (message.getComplaintId() != null) {
            sourcePart =
                    "COMPLAINT:"
                            + message.getComplaintId();

        } else if (message.getOrderId() != null) {
            sourcePart =
                    "ORDER:"
                            + message.getOrderId()
                            + ":"
                            + message.getTriggerEventType();

        } else {
            sourcePart =
                    message.getSourceType()
                            + ":"
                            + message.getTriggerEventType()
                            + ":"
                            + message.getUserId()
                            + ":"
                            + message.getOccurTime();
        }

        return "RULE:"
                + rule.getId()
                + ":"
                + sourcePart;
    }

    private Integer resolveSubjectType(
            RiskAnalyzeMessage message) {

        if ("DEVICE_CONTEXT".equals(message.getSourceType())
                && StringUtils.hasText(
                message.getDeviceFingerprint())) {
            return RiskSubjectTypeEnum.DEVICE.getCode();
        }

        if (message.getRunnerId() != null) {
            return RiskSubjectTypeEnum.RUNNER.getCode();
        }

        if (message.getOrderId() != null) {
            return RiskSubjectTypeEnum.ORDER.getCode();
        }

        return RiskSubjectTypeEnum.USER.getCode();
    }

    private String resolveCaseTitle(
            RiskRule rule,
            RiskEvent event) {

        String caseTitleFromAction =
                getString(
                        readJson(rule.getActionJson()),
                        "caseTitle",
                        null
                );

        if (StringUtils.hasText(caseTitleFromAction)) {
            return caseTitleFromAction;
        }

        return "风控案件 - "
                + event.getEventName();
    }

    private JsonNode readJson(
            String json) {

        if (!StringUtils.hasText(json)) {
            return objectMapper.createObjectNode();
        }

        try {
            return objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            return objectMapper.createObjectNode();
        }
    }

    private int getInt(
            JsonNode node,
            String fieldName,
            int defaultValue) {

        if (node == null
                || !node.has(fieldName)
                || node.get(fieldName).isNull()) {
            return defaultValue;
        }

        return node.get(fieldName).asInt(defaultValue);
    }

    private String getString(
            JsonNode node,
            String fieldName,
            String defaultValue) {

        if (node == null
                || !node.has(fieldName)
                || node.get(fieldName).isNull()) {
            return defaultValue;
        }

        return node.get(fieldName).asText(defaultValue);
    }

    private Map<String, Object> buildMap(
            Object... keyValues) {

        Map<String, Object> map =
                new LinkedHashMap<>();

        if (keyValues == null) {
            return map;
        }

        if (keyValues.length % 2 != 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风控详情参数数量不合法"
            );
        }

        for (int i = 0; i < keyValues.length; i += 2) {
            Object key =
                    keyValues[i];

            if (!(key instanceof String keyString)) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "风控详情参数key不合法"
                );
            }

            map.put(
                    keyString,
                    keyValues[i + 1]
            );
        }

        return map;
    }

    private String toJson(
            Object value) {

        if (value == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    /**
     * 规则命中结果。
     */
    private record RuleHitResult(
            boolean hit,
            String message,
            Map<String, Object> evidence) {

        static RuleHitResult hit(
                String message,
                Map<String, Object> evidence) {

            return new RuleHitResult(
                    true,
                    message,
                    evidence
            );
        }

        static RuleHitResult notHit(
                String message) {

            return new RuleHitResult(
                    false,
                    message,
                    Map.of()
            );
        }

        static RuleHitResult notHit(
                String message,
                Map<String, Object> evidence) {

            return new RuleHitResult(
                    false,
                    message,
                    evidence
            );
        }
    }
}