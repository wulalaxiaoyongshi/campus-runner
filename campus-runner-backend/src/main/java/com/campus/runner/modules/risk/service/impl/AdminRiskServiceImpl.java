package com.campus.runner.modules.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.risk.cache.RiskCacheService;
import com.campus.runner.modules.risk.cache.RiskRedisKeyBuilder;
import com.campus.runner.modules.risk.dto.*;
import com.campus.runner.modules.risk.entity.*;
import com.campus.runner.modules.risk.enums.*;
import com.campus.runner.modules.risk.mapper.*;
import com.campus.runner.modules.risk.service.AdminRiskService;
import com.campus.runner.modules.risk.support.RiskNoGenerator;
import com.campus.runner.modules.risk.vo.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * P09 后台异常交易与风控 Service 实现。
 *
 * 覆盖后台 14 个接口：
 * 1. 分页查询风险名单
 * 2. 新增风险名单
 * 3. 移除风险名单
 * 4. 分页查询风控案件
 * 5. 查询风控案件详情
 * 6. 分派风控案件
 * 7. 处理风控案件
 * 8. 分页查询风险事件
 * 9. 查询风险事件详情
 * 10. 分页查询风控规则
 * 11. 新增风控规则
 * 12. 修改风控规则
 * 13. 删除未启用风控规则
 * 14. 查询风控统计
 */
@Service
@RequiredArgsConstructor
public class AdminRiskServiceImpl implements AdminRiskService {

    private static final Long NOT_DELETED = 0L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final String BLACKLIST_ADD_KEY_PREFIX =
            "RISK:BLACKLIST:ADD:";

    private static final String BLACKLIST_REMOVE_KEY_PREFIX =
            "RISK:BLACKLIST:REMOVE:";

    private static final String CASE_ASSIGN_KEY_PREFIX =
            "RISK:CASE:ASSIGN:";

    private static final String CASE_HANDLE_KEY_PREFIX =
            "RISK:CASE:HANDLE:";

    private static final String RULE_CREATE_KEY_PREFIX =
            "RISK:RULE:CREATE:";

    private static final String RULE_UPDATE_KEY_PREFIX =
            "RISK:RULE:UPDATE:";

    private static final String RULE_DELETE_KEY_PREFIX =
            "RISK:RULE:DELETE:";

    private final RiskBlacklistMapper riskBlacklistMapper;

    private final RiskRuleMapper riskRuleMapper;

    private final RiskEventMapper riskEventMapper;

    private final RiskCaseMapper riskCaseMapper;

    private final RiskCaseLogMapper riskCaseLogMapper;

    private final RiskAppealMapper riskAppealMapper;

    private final RiskDeviceContextMapper riskDeviceContextMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    private final RiskCacheService riskCacheService;

    private final RiskRedisKeyBuilder riskRedisKeyBuilder;

    // =========================================================
    // 第 5 批：风险名单
    // =========================================================

    @Override
    public PageResult<RiskBlacklistVO> pageBlacklists(
            RiskBlacklistPageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizePage(
                queryDTO
        );

        LambdaQueryWrapper<RiskBlacklist> wrapper =
                new LambdaQueryWrapper<>();

        if (queryDTO.getSubjectType() != null) {
            wrapper.eq(
                    RiskBlacklist::getSubjectType,
                    queryDTO.getSubjectType()
            );
        }

        if (StringUtils.hasText(queryDTO.getSubjectValue())) {
            wrapper.like(
                    RiskBlacklist::getSubjectValue,
                    queryDTO.getSubjectValue().trim()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskBlacklist::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RiskBlacklist::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskBlacklist::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getPhone())) {
            wrapper.eq(
                    RiskBlacklist::getPhone,
                    queryDTO.getPhone().trim()
            );
        }

        if (queryDTO.getBlacklistLevel() != null) {
            wrapper.eq(
                    RiskBlacklist::getBlacklistLevel,
                    queryDTO.getBlacklistLevel()
            );
        }

        if (queryDTO.getBlacklistStatus() != null) {
            wrapper.eq(
                    RiskBlacklist::getBlacklistStatus,
                    queryDTO.getBlacklistStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskBlacklist::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskBlacklist::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                RiskBlacklist::getCreateTime
        );
        wrapper.orderByDesc(
                RiskBlacklist::getId
        );

        IPage<RiskBlacklist> page =
                riskBlacklistMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RiskBlacklistVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toBlacklistVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskOperationVO createBlacklist(
            RiskBlacklistCreateDTO createDTO) {

        AdminUser adminUser = getCurrentEnabledAdmin();

        normalizeCreateBlacklistDTO(createDTO);
        validateCreateBlacklistDTO(createDTO);

        String activeKey =
                riskRedisKeyBuilder
                        .buildBlacklistActiveKey(
                                createDTO.getSubjectType(),
                                createDTO.getSubjectValue()
                        );

        if (!StringUtils.hasText(activeKey)) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID
            );
        }

        String idempotentKey =
                BLACKLIST_ADD_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + createDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation",
                                "RISK_BLACKLIST_ADD",
                                "operatorId",
                                adminUser.getId(),
                                "subjectType",
                                createDTO.getSubjectType(),
                                "subjectValue",
                                createDTO.getSubjectValue(),
                                "blacklistLevel",
                                createDTO.getBlacklistLevel(),
                                "reasonType",
                                defaultString(createDTO.getReasonType()),
                                "reasonText",
                                createDTO.getReasonText(),
                                "expireTime",
                                defaultString(
                                        createDTO.getExpireTime()
                                )
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_BLACKLIST_ADD
                        .getCode(),
                null,
                activeKey,
                requestHash,
                null,
                adminUser.getId(),
                RiskOperationVO.class,
                () -> doCreateBlacklist(
                        createDTO,
                        activeKey,
                        adminUser
                )
        );
    }

    private RiskOperationVO doCreateBlacklist(
            RiskBlacklistCreateDTO createDTO,
            String activeKey,
            AdminUser adminUser) {

        RiskBlacklist existing =
                riskBlacklistMapper
                        .selectActiveByActiveKeyForUpdate(
                                activeKey
                        );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_DUPLICATED
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        RiskBlacklist blacklist =
                new RiskBlacklist();

        blacklist.setSchoolId(DEFAULT_SCHOOL_ID);
        blacklist.setCampusId(DEFAULT_CAMPUS_ID);

        blacklist.setBlacklistNo(
                RiskNoGenerator.blacklistNo()
        );

        blacklist.setSubjectType(
                createDTO.getSubjectType()
        );
        blacklist.setSubjectId(
                createDTO.getSubjectId()
        );
        blacklist.setSubjectValue(
                createDTO.getSubjectValue()
        );

        fillBlacklistSubjectFields(
                blacklist,
                createDTO.getSubjectType(),
                createDTO.getSubjectValue(),
                createDTO.getUserId(),
                createDTO.getRunnerId(),
                createDTO.getDeviceFingerprint(),
                createDTO.getPhone()
        );

        blacklist.setBlacklistLevel(
                createDTO.getBlacklistLevel()
        );
        blacklist.setBlacklistStatus(
                RiskBlacklistStatusEnum
                        .ACTIVE
                        .getCode()
        );
        blacklist.setReasonType(
                createDTO.getReasonType()
        );
        blacklist.setReasonText(
                createDTO.getReasonText()
        );

        blacklist.setSourceType(
                RiskBlacklistSourceTypeEnum
                        .ADMIN
                        .getCode()
        );
        blacklist.setSourceCaseId(null);
        blacklist.setSourceEventId(null);

        blacklist.setEffectiveTime(now);
        blacklist.setExpireTime(
                createDTO.getExpireTime()
        );

        blacklist.setRemoveUser(null);
        blacklist.setRemoveTime(null);
        blacklist.setRemoveReason(null);

        blacklist.setActiveKey(activeKey);
        blacklist.setVersion(0);

        blacklist.setCreateUser(
                adminUser.getId()
        );
        blacklist.setUpdateUser(
                adminUser.getId()
        );
        blacklist.setDeleted(NOT_DELETED);

        int rows =
                riskBlacklistMapper.insert(
                        blacklist
                );

        if (rows != 1
                || blacklist.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风险名单保存失败"
            );
        }

        riskCacheService.putActiveBlacklist(
                activeKey,
                blacklist
        );

        return RiskOperationVO
                .builder()
                .bizId(blacklist.getId())
                .bizNo(blacklist.getBlacklistNo())
                .bizType("RISK_BLACKLIST")
                .status(blacklist.getBlacklistStatus())
                .statusName(
                        RiskBlacklistStatusEnum.getDesc(
                                blacklist.getBlacklistStatus()
                        )
                )
                .operatorId(adminUser.getId())
                .operationTime(now)
                .operationDesc("新增风险名单成功")
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskOperationVO removeBlacklist(
            Long blacklistId,
            RiskBlacklistRemoveDTO removeDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        validateId(
                blacklistId,
                "风险名单ID不合法"
        );

        normalizeRemoveBlacklistDTO(
                removeDTO
        );

        String idempotentKey =
                BLACKLIST_REMOVE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + blacklistId
                        + ":"
                        + removeDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation",
                                "RISK_BLACKLIST_REMOVE",
                                "operatorId",
                                adminUser.getId(),
                                "blacklistId",
                                blacklistId,
                                "removeReason",
                                removeDTO.getRemoveReason(),
                                "version",
                                removeDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_BLACKLIST_REMOVE
                        .getCode(),
                blacklistId,
                String.valueOf(blacklistId),
                requestHash,
                null,
                adminUser.getId(),
                RiskOperationVO.class,
                () -> doRemoveBlacklist(
                        blacklistId,
                        removeDTO,
                        adminUser
                )
        );
    }

    private RiskOperationVO doRemoveBlacklist(
            Long blacklistId,
            RiskBlacklistRemoveDTO removeDTO,
            AdminUser adminUser) {

        RiskBlacklist blacklist =
                riskBlacklistMapper
                        .selectByIdForUpdate(
                                blacklistId
                        );

        if (blacklist == null
                || isDeleted(blacklist.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_NOT_FOUND
            );
        }

        if (!RiskBlacklistStatusEnum
                .ACTIVE
                .getCode()
                .equals(blacklist.getBlacklistStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_STATUS_NOT_ALLOWED
            );
        }

        String oldActiveKey =
                blacklist.getActiveKey();

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<RiskBlacklist> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskBlacklist::getId,
                blacklist.getId()
        );
        wrapper.eq(
                RiskBlacklist::getVersion,
                safeVersion(blacklist.getVersion())
        );
        wrapper.eq(
                RiskBlacklist::getVersion,
                removeDTO.getVersion()
        );
        wrapper.eq(
                RiskBlacklist::getBlacklistStatus,
                RiskBlacklistStatusEnum
                        .ACTIVE
                        .getCode()
        );
        wrapper.eq(
                RiskBlacklist::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskBlacklist::getBlacklistStatus,
                RiskBlacklistStatusEnum
                        .REMOVED
                        .getCode()
        );
        wrapper.set(
                RiskBlacklist::getActiveKey,
                null
        );
        wrapper.set(
                RiskBlacklist::getRemoveUser,
                adminUser.getId()
        );
        wrapper.set(
                RiskBlacklist::getRemoveTime,
                now
        );
        wrapper.set(
                RiskBlacklist::getRemoveReason,
                removeDTO.getRemoveReason()
        );
        wrapper.set(
                RiskBlacklist::getUpdateUser,
                adminUser.getId()
        );
        wrapper.set(
                RiskBlacklist::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                riskBlacklistMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_CONCURRENT_CHANGED
            );
        }

        riskCacheService.evictActiveBlacklist(
                oldActiveKey
        );

        RiskBlacklist updated =
                riskBlacklistMapper.selectById(
                        blacklist.getId()
                );

        return RiskOperationVO
                .builder()
                .bizId(updated.getId())
                .bizNo(updated.getBlacklistNo())
                .bizType("RISK_BLACKLIST")
                .status(updated.getBlacklistStatus())
                .statusName(
                        RiskBlacklistStatusEnum.getDesc(
                                updated.getBlacklistStatus()
                        )
                )
                .operatorId(adminUser.getId())
                .operationTime(now)
                .operationDesc("移除风险名单成功")
                .build();
    }

    // =========================================================
    // 第 5 批：风控规则
    // =========================================================

    @Override
    public PageResult<RiskRuleVO> pageRules(
            RiskRulePageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizePage(
                queryDTO
        );

        LambdaQueryWrapper<RiskRule> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getRuleCode())) {
            wrapper.like(
                    RiskRule::getRuleCode,
                    queryDTO.getRuleCode().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleName())) {
            wrapper.like(
                    RiskRule::getRuleName,
                    queryDTO.getRuleName().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleCategory())) {
            wrapper.eq(
                    RiskRule::getRuleCategory,
                    queryDTO.getRuleCategory().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getTriggerEventType())) {
            wrapper.eq(
                    RiskRule::getTriggerEventType,
                    queryDTO.getTriggerEventType().trim()
            );
        }

        if (queryDTO.getRuleStatus() != null) {
            wrapper.eq(
                    RiskRule::getRuleStatus,
                    queryDTO.getRuleStatus()
            );
        }

        if (queryDTO.getRiskLevel() != null) {
            wrapper.eq(
                    RiskRule::getRiskLevel,
                    queryDTO.getRiskLevel()
            );
        }

        wrapper.orderByDesc(
                RiskRule::getRuleStatus
        );
        wrapper.orderByDesc(
                RiskRule::getRiskLevel
        );
        wrapper.orderByDesc(
                RiskRule::getRiskScore
        );
        wrapper.orderByDesc(
                RiskRule::getUpdateTime
        );

        IPage<RiskRule> page =
                riskRuleMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RiskRuleVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toRuleVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskRuleVO createRule(
            RiskRuleCreateDTO createDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeCreateRuleDTO(createDTO);
        validateCreateRuleDTO(createDTO);

        String idempotentKey =
                RULE_CREATE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + createDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "RISK_RULE_CREATE",
                                "operatorId",
                                adminUser.getId(),
                                "ruleCode",
                                createDTO.getRuleCode(),
                                "ruleName",
                                createDTO.getRuleName(),
                                "ruleCategory",
                                createDTO.getRuleCategory(),
                                "triggerEventType",
                                createDTO.getTriggerEventType(),
                                "riskLevel",
                                createDTO.getRiskLevel(),
                                "riskScore",
                                createDTO.getRiskScore(),
                                "ruleStatus",
                                createDTO.getRuleStatus(),
                                "conditionJson",
                                createDTO.getConditionJson(),
                                "actionJson",
                                createDTO.getActionJson(),
                                "autoCreateCase",
                                createDTO.getAutoCreateCase(),
                                "casePriority",
                                createDTO.getCasePriority()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_RULE_CREATE
                        .getCode(),
                null,
                createDTO.getRuleCode(),
                requestHash,
                null,
                adminUser.getId(),
                RiskRuleVO.class,
                () -> doCreateRule(
                        createDTO,
                        adminUser
                )
        );
    }

    private RiskRuleVO doCreateRule(
            RiskRuleCreateDTO createDTO,
            AdminUser adminUser) {

        RiskRule existing =
                riskRuleMapper.selectByRuleCode(
                        createDTO.getRuleCode()
                );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CODE_DUPLICATED
            );
        }

        RiskRule rule =
                new RiskRule();

        rule.setSchoolId(DEFAULT_SCHOOL_ID);
        rule.setCampusId(DEFAULT_CAMPUS_ID);

        rule.setRuleCode(
                createDTO.getRuleCode()
        );
        rule.setRuleName(
                createDTO.getRuleName()
        );
        rule.setRuleCategory(
                createDTO.getRuleCategory()
        );
        rule.setTriggerEventType(
                createDTO.getTriggerEventType()
        );
        rule.setRiskLevel(
                createDTO.getRiskLevel()
        );
        rule.setRiskScore(
                createDTO.getRiskScore()
        );
        rule.setRuleStatus(
                createDTO.getRuleStatus()
        );
        rule.setConditionJson(
                createDTO.getConditionJson()
        );
        rule.setActionJson(
                createDTO.getActionJson()
        );
        rule.setAutoCreateCase(
                createDTO.getAutoCreateCase()
        );
        rule.setCasePriority(
                createDTO.getCasePriority()
        );
        rule.setRemark(
                createDTO.getRemark()
        );

        rule.setVersion(0);
        rule.setCreateUser(
                adminUser.getId()
        );
        rule.setUpdateUser(
                adminUser.getId()
        );
        rule.setDeleted(NOT_DELETED);

        int rows =
                riskRuleMapper.insert(rule);

        if (rows != 1
                || rule.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风控规则保存失败"
            );
        }

        evictRuleCache(rule);

        return toRuleVO(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskRuleVO updateRule(
            Long ruleId,
            RiskRuleUpdateDTO updateDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        validateId(
                ruleId,
                "风控规则ID不合法"
        );

        normalizeUpdateRuleDTO(updateDTO);
        validateUpdateRuleDTO(updateDTO);

        String idempotentKey =
                RULE_UPDATE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + ruleId
                        + ":"
                        + updateDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "RISK_RULE_UPDATE",
                                "operatorId",
                                adminUser.getId(),
                                "ruleId",
                                ruleId,
                                "ruleName",
                                updateDTO.getRuleName(),
                                "ruleCategory",
                                updateDTO.getRuleCategory(),
                                "triggerEventType",
                                updateDTO.getTriggerEventType(),
                                "riskLevel",
                                updateDTO.getRiskLevel(),
                                "riskScore",
                                updateDTO.getRiskScore(),
                                "ruleStatus",
                                updateDTO.getRuleStatus(),
                                "conditionJson",
                                updateDTO.getConditionJson(),
                                "actionJson",
                                updateDTO.getActionJson(),
                                "autoCreateCase",
                                updateDTO.getAutoCreateCase(),
                                "casePriority",
                                updateDTO.getCasePriority(),
                                "version",
                                updateDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_RULE_UPDATE
                        .getCode(),
                ruleId,
                String.valueOf(ruleId),
                requestHash,
                null,
                adminUser.getId(),
                RiskRuleVO.class,
                () -> doUpdateRule(
                        ruleId,
                        updateDTO,
                        adminUser
                )
        );
    }

    private RiskRuleVO doUpdateRule(
            Long ruleId,
            RiskRuleUpdateDTO updateDTO,
            AdminUser adminUser) {

        RiskRule rule =
                riskRuleMapper.selectByIdForUpdate(
                        ruleId
                );

        if (rule == null
                || isDeleted(rule.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_NOT_FOUND
            );
        }

        String oldTriggerEventType =
                rule.getTriggerEventType();

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<RiskRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskRule::getId,
                rule.getId()
        );
        wrapper.eq(
                RiskRule::getVersion,
                safeVersion(rule.getVersion())
        );
        wrapper.eq(
                RiskRule::getVersion,
                updateDTO.getVersion()
        );
        wrapper.eq(
                RiskRule::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskRule::getRuleName,
                updateDTO.getRuleName()
        );
        wrapper.set(
                RiskRule::getRuleCategory,
                updateDTO.getRuleCategory()
        );
        wrapper.set(
                RiskRule::getTriggerEventType,
                updateDTO.getTriggerEventType()
        );
        wrapper.set(
                RiskRule::getRiskLevel,
                updateDTO.getRiskLevel()
        );
        wrapper.set(
                RiskRule::getRiskScore,
                updateDTO.getRiskScore()
        );
        wrapper.set(
                RiskRule::getRuleStatus,
                updateDTO.getRuleStatus()
        );
        wrapper.set(
                RiskRule::getConditionJson,
                updateDTO.getConditionJson()
        );
        wrapper.set(
                RiskRule::getActionJson,
                updateDTO.getActionJson()
        );
        wrapper.set(
                RiskRule::getAutoCreateCase,
                updateDTO.getAutoCreateCase()
        );
        wrapper.set(
                RiskRule::getCasePriority,
                updateDTO.getCasePriority()
        );
        wrapper.set(
                RiskRule::getRemark,
                updateDTO.getRemark()
        );
        wrapper.set(
                RiskRule::getUpdateTime,
                now
        );
        wrapper.set(
                RiskRule::getUpdateUser,
                adminUser.getId()
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                riskRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONCURRENT_CHANGED
            );
        }

        RiskRule updated =
                riskRuleMapper.selectById(
                        rule.getId()
                );

        evictRuleCache(rule);
        evictRuleCache(updated);

        if (!Objects.equals(
                oldTriggerEventType,
                updated.getTriggerEventType())) {
            riskCacheService.evictActiveRulesByTriggerEventType(
                    updated.getSchoolId(),
                    updated.getCampusId(),
                    oldTriggerEventType
            );
        }

        return toRuleVO(updated);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskOperationVO deleteRule(
            Long ruleId,
            RiskRuleDeleteDTO deleteDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        validateId(
                ruleId,
                "风控规则ID不合法"
        );

        normalizeDeleteRuleDTO(
                deleteDTO
        );

        String idempotentKey =
                RULE_DELETE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + ruleId
                        + ":"
                        + deleteDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation",
                                "RISK_RULE_DELETE",
                                "operatorId",
                                adminUser.getId(),
                                "ruleId",
                                ruleId,
                                "deleteReason",
                                defaultString(
                                        deleteDTO.getDeleteReason()
                                ),
                                "version",
                                deleteDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_RULE_DELETE
                        .getCode(),
                ruleId,
                String.valueOf(ruleId),
                requestHash,
                null,
                adminUser.getId(),
                RiskOperationVO.class,
                () -> doDeleteRule(
                        ruleId,
                        deleteDTO,
                        adminUser
                )
        );
    }

    private RiskOperationVO doDeleteRule(
            Long ruleId,
            RiskRuleDeleteDTO deleteDTO,
            AdminUser adminUser) {

        RiskRule rule =
                riskRuleMapper.selectByIdForUpdate(
                        ruleId
                );

        if (rule == null
                || isDeleted(rule.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_NOT_FOUND
            );
        }

        if (RiskRuleStatusEnum
                .ENABLED
                .getCode()
                .equals(rule.getRuleStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_STATUS_NOT_ALLOWED,
                    "启用中的风控规则不能删除，请先停用"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<RiskRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskRule::getId,
                rule.getId()
        );
        wrapper.eq(
                RiskRule::getVersion,
                safeVersion(rule.getVersion())
        );
        wrapper.eq(
                RiskRule::getVersion,
                deleteDTO.getVersion()
        );
        wrapper.eq(
                RiskRule::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskRule::getDeleted,
                System.currentTimeMillis()
        );
        wrapper.set(
                RiskRule::getUpdateTime,
                now
        );
        wrapper.set(
                RiskRule::getUpdateUser,
                adminUser.getId()
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                riskRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONCURRENT_CHANGED
            );
        }

        evictRuleCache(rule);

        return RiskOperationVO
                .builder()
                .bizId(rule.getId())
                .bizNo(rule.getRuleCode())
                .bizType("RISK_RULE")
                .status(rule.getRuleStatus())
                .statusName(
                        RiskRuleStatusEnum.getDesc(
                                rule.getRuleStatus()
                        )
                )
                .operatorId(adminUser.getId())
                .operationTime(now)
                .operationDesc("删除风控规则成功")
                .build();
    }

    // =========================================================
    // 第 6 批：风控案件
    // =========================================================

    @Override
    public PageResult<RiskCaseVO> pageCases(
            RiskCasePageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizePage(
                queryDTO
        );

        LambdaQueryWrapper<RiskCase> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getCaseNo())) {
            wrapper.like(
                    RiskCase::getCaseNo,
                    queryDTO.getCaseNo().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getSourceEventNo())) {
            wrapper.like(
                    RiskCase::getSourceEventNo,
                    queryDTO.getSourceEventNo().trim()
            );
        }

        if (queryDTO.getSubjectType() != null) {
            wrapper.eq(
                    RiskCase::getSubjectType,
                    queryDTO.getSubjectType()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskCase::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RiskCase::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    RiskCase::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    RiskCase::getOrderNo,
                    queryDTO.getOrderNo().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskCase::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        if (queryDTO.getRiskLevel() != null) {
            wrapper.eq(
                    RiskCase::getRiskLevel,
                    queryDTO.getRiskLevel()
            );
        }

        if (queryDTO.getCasePriority() != null) {
            wrapper.eq(
                    RiskCase::getCasePriority,
                    queryDTO.getCasePriority()
            );
        }

        if (queryDTO.getCaseStatus() != null) {
            wrapper.eq(
                    RiskCase::getCaseStatus,
                    queryDTO.getCaseStatus()
            );
        }

        if (queryDTO.getAssignedAdminId() != null) {
            wrapper.eq(
                    RiskCase::getAssignedAdminId,
                    queryDTO.getAssignedAdminId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskCase::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskCase::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                RiskCase::getCasePriority
        );
        wrapper.orderByDesc(
                RiskCase::getRiskLevel
        );
        wrapper.orderByDesc(
                RiskCase::getCreateTime
        );

        IPage<RiskCase> page =
                riskCaseMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RiskCaseVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toCaseVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    public RiskCaseDetailVO getCaseDetail(
            Long caseId) {

        getCurrentEnabledAdmin();

        RiskCase riskCase =
                getExistingCase(
                        caseId
                );

        RiskEvent sourceEvent =
                riskCase.getSourceEventId() == null
                        ? null
                        : riskEventMapper.selectById(
                        riskCase.getSourceEventId()
                );

        LambdaQueryWrapper<RiskCaseLog> logWrapper =
                new LambdaQueryWrapper<>();

        logWrapper.eq(
                RiskCaseLog::getCaseId,
                riskCase.getId()
        );
        logWrapper.orderByAsc(
                RiskCaseLog::getCreateTime
        );
        logWrapper.orderByAsc(
                RiskCaseLog::getId
        );

        List<RiskCaseLogVO> logs =
                riskCaseLogMapper
                        .selectList(logWrapper)
                        .stream()
                        .map(this::toCaseLogVO)
                        .toList();

        LambdaQueryWrapper<RiskAppeal> appealWrapper =
                new LambdaQueryWrapper<>();

        appealWrapper.eq(
                RiskAppeal::getRiskCaseId,
                riskCase.getId()
        );
        appealWrapper.orderByDesc(
                RiskAppeal::getCreateTime
        );

        List<RiskAppealVO> appeals =
                riskAppealMapper
                        .selectList(appealWrapper)
                        .stream()
                        .map(this::toAppealVO)
                        .toList();

        return RiskCaseDetailVO
                .builder()
                .riskCase(
                        toCaseVO(riskCase)
                )
                .sourceEvent(
                        sourceEvent == null
                                ? null
                                : toEventVO(sourceEvent)
                )
                .logs(logs)
                .appeals(appeals)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskOperationVO assignCase(
            Long caseId,
            RiskCaseAssignDTO assignDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        validateId(
                caseId,
                "风控案件ID不合法"
        );

        normalizeAssignDTO(
                assignDTO
        );

        String idempotentKey =
                CASE_ASSIGN_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + caseId
                        + ":"
                        + assignDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation",
                                "RISK_CASE_ASSIGN",
                                "operatorId",
                                adminUser.getId(),
                                "caseId",
                                caseId,
                                "assignedAdminId",
                                assignDTO.getAssignedAdminId(),
                                "assignReason",
                                defaultString(
                                        assignDTO.getAssignReason()
                                ),
                                "version",
                                assignDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_CASE_ASSIGN
                        .getCode(),
                caseId,
                String.valueOf(caseId),
                requestHash,
                null,
                adminUser.getId(),
                RiskOperationVO.class,
                () -> doAssignCase(
                        caseId,
                        assignDTO,
                        adminUser
                )
        );
    }

    private RiskOperationVO doAssignCase(
            Long caseId,
            RiskCaseAssignDTO assignDTO,
            AdminUser adminUser) {

        RiskCase riskCase =
                riskCaseMapper.selectByIdForUpdate(
                        caseId
                );

        if (riskCase == null
                || isDeleted(riskCase.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_NOT_FOUND
            );
        }

        if (!RiskCaseStatusEnum.canAssign(
                riskCase.getCaseStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_STATUS_NOT_ALLOWED
            );
        }

        AdminUser assignedAdmin =
                adminUserMapper.selectById(
                        assignDTO.getAssignedAdminId()
                );

        if (assignedAdmin == null
                || isDeleted(assignedAdmin.getDeleted())
                || !ADMIN_STATUS_ENABLED.equals(
                assignedAdmin.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_ASSIGN_ADMIN_INVALID
            );
        }

        Integer fromStatus =
                riskCase.getCaseStatus();

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<RiskCase> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskCase::getId,
                riskCase.getId()
        );
        wrapper.eq(
                RiskCase::getVersion,
                safeVersion(riskCase.getVersion())
        );
        wrapper.eq(
                RiskCase::getVersion,
                assignDTO.getVersion()
        );
        wrapper.eq(
                RiskCase::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskCase::getCaseStatus,
                RiskCaseStatusEnum
                        .WAIT_HANDLE
                        .getCode()
        );
        wrapper.set(
                RiskCase::getAssignedAdminId,
                assignedAdmin.getId()
        );
        wrapper.set(
                RiskCase::getAssignedTime,
                now
        );
        wrapper.set(
                RiskCase::getUpdateTime,
                now
        );
        wrapper.set(
                RiskCase::getUpdateUser,
                adminUser.getId()
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                riskCaseMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_CONCURRENT_CHANGED
            );
        }

        RiskCase updated =
                riskCaseMapper.selectById(
                        riskCase.getId()
                );

        saveCaseLog(
                updated,
                RiskCaseLogActionTypeEnum.ASSIGN.getCode(),
                fromStatus,
                updated.getCaseStatus(),
                RiskOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "分派风控案件给管理员：" + assignedAdmin.getRealName(),
                Map.of(
                        "assignedAdminId",
                        assignedAdmin.getId(),
                        "assignedAdminName",
                        defaultString(
                                assignedAdmin.getRealName()
                        ),
                        "assignReason",
                        defaultString(
                                assignDTO.getAssignReason()
                        )
                )
        );

        return RiskOperationVO
                .builder()
                .bizId(updated.getId())
                .bizNo(updated.getCaseNo())
                .bizType("RISK_CASE")
                .status(updated.getCaseStatus())
                .statusName(
                        RiskCaseStatusEnum.getDesc(
                                updated.getCaseStatus()
                        )
                )
                .operatorId(adminUser.getId())
                .operationTime(now)
                .operationDesc("风控案件分派成功")
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskOperationVO handleCase(
            Long caseId,
            RiskCaseHandleDTO handleDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        validateId(
                caseId,
                "风控案件ID不合法"
        );

        normalizeHandleDTO(
                handleDTO
        );
        validateHandleDTO(
                handleDTO
        );

        String idempotentKey =
                CASE_HANDLE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + caseId
                        + ":"
                        + handleDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation",
                                "RISK_CASE_HANDLE",
                                "operatorId",
                                adminUser.getId(),
                                "caseId",
                                caseId,
                                "handleAction",
                                handleDTO.getHandleAction(),
                                "handleResult",
                                handleDTO.getHandleResult(),
                                "addBlacklistFlag",
                                Boolean.TRUE.equals(
                                        handleDTO.getAddBlacklistFlag()
                                ),
                                "blacklistLevel",
                                handleDTO.getBlacklistLevel() == null
                                        ? 0
                                        : handleDTO.getBlacklistLevel(),
                                "blacklistExpireTime",
                                defaultString(
                                        handleDTO.getBlacklistExpireTime()
                                ),
                                "version",
                                handleDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RISK_CASE_HANDLE
                        .getCode(),
                caseId,
                String.valueOf(caseId),
                requestHash,
                null,
                adminUser.getId(),
                RiskOperationVO.class,
                () -> doHandleCase(
                        caseId,
                        handleDTO,
                        adminUser
                )
        );
    }

    private RiskOperationVO doHandleCase(
            Long caseId,
            RiskCaseHandleDTO handleDTO,
            AdminUser adminUser) {

        RiskCase riskCase =
                riskCaseMapper.selectByIdForUpdate(
                        caseId
                );

        if (riskCase == null
                || isDeleted(riskCase.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_NOT_FOUND
            );
        }

        if (!RiskCaseStatusEnum.canHandle(
                riskCase.getCaseStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_STATUS_NOT_ALLOWED
            );
        }

        Integer fromStatus =
                riskCase.getCaseStatus();

        Integer toStatus =
                resolveCaseStatusAfterHandle(
                        handleDTO.getHandleAction()
                );

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<RiskCase> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                RiskCase::getId,
                riskCase.getId()
        );
        wrapper.eq(
                RiskCase::getVersion,
                safeVersion(riskCase.getVersion())
        );
        wrapper.eq(
                RiskCase::getVersion,
                handleDTO.getVersion()
        );
        wrapper.eq(
                RiskCase::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                RiskCase::getCaseStatus,
                toStatus
        );
        wrapper.set(
                RiskCase::getHandleAdminId,
                adminUser.getId()
        );
        wrapper.set(
                RiskCase::getHandleTime,
                now
        );
        wrapper.set(
                RiskCase::getHandleAction,
                handleDTO.getHandleAction()
        );
        wrapper.set(
                RiskCase::getHandleResult,
                handleDTO.getHandleResult()
        );
        wrapper.set(
                RiskCase::getUpdateTime,
                now
        );
        wrapper.set(
                RiskCase::getUpdateUser,
                adminUser.getId()
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                riskCaseMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_CONCURRENT_CHANGED
            );
        }

        RiskCase updated =
                riskCaseMapper.selectById(
                        riskCase.getId()
                );

        RiskBlacklist createdBlacklist = null;

        if (Boolean.TRUE.equals(
                handleDTO.getAddBlacklistFlag())
                || RiskCaseHandleActionEnum
                .BLACKLIST
                .getCode()
                .equals(handleDTO.getHandleAction())) {

            createdBlacklist =
                    createBlacklistFromCase(
                            updated,
                            handleDTO,
                            adminUser
                    );
        }

        saveCaseLog(
                updated,
                RiskCaseLogActionTypeEnum.HANDLE.getCode(),
                fromStatus,
                toStatus,
                RiskOperatorTypeEnum.ADMIN.getCode(),
                adminUser.getId(),
                "处理风控案件：" + RiskCaseHandleActionEnum.getDesc(
                        handleDTO.getHandleAction()
                ),
                Map.of(
                        "handleAction",
                        handleDTO.getHandleAction(),
                        "handleResult",
                        handleDTO.getHandleResult(),
                        "createdBlacklistId",
                        createdBlacklist == null
                                ? 0L
                                : createdBlacklist.getId()
                )
        );

        markSourceEventProcessed(
                updated,
                adminUser.getId()
        );

        return RiskOperationVO
                .builder()
                .bizId(updated.getId())
                .bizNo(updated.getCaseNo())
                .bizType("RISK_CASE")
                .status(updated.getCaseStatus())
                .statusName(
                        RiskCaseStatusEnum.getDesc(
                                updated.getCaseStatus()
                        )
                )
                .operatorId(adminUser.getId())
                .operationTime(now)
                .operationDesc("风控案件处理成功")
                .build();
    }

    // =========================================================
    // 第 6 批：风险事件
    // =========================================================

    @Override
    public PageResult<RiskEventVO> pageEvents(
            RiskEventPageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizePage(
                queryDTO
        );

        LambdaQueryWrapper<RiskEvent> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getEventNo())) {
            wrapper.like(
                    RiskEvent::getEventNo,
                    queryDTO.getEventNo().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getEventType())) {
            wrapper.eq(
                    RiskEvent::getEventType,
                    queryDTO.getEventType().trim()
            );
        }

        if (queryDTO.getSubjectType() != null) {
            wrapper.eq(
                    RiskEvent::getSubjectType,
                    queryDTO.getSubjectType()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskEvent::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RiskEvent::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    RiskEvent::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    RiskEvent::getOrderNo,
                    queryDTO.getOrderNo().trim()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskEvent::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        if (queryDTO.getRiskLevel() != null) {
            wrapper.eq(
                    RiskEvent::getRiskLevel,
                    queryDTO.getRiskLevel()
            );
        }

        if (queryDTO.getEventStatus() != null) {
            wrapper.eq(
                    RiskEvent::getEventStatus,
                    queryDTO.getEventStatus()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleCode())) {
            wrapper.eq(
                    RiskEvent::getRuleCode,
                    queryDTO.getRuleCode().trim()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskEvent::getOccurTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskEvent::getOccurTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                RiskEvent::getRiskLevel
        );
        wrapper.orderByDesc(
                RiskEvent::getRiskScore
        );
        wrapper.orderByDesc(
                RiskEvent::getOccurTime
        );

        IPage<RiskEvent> page =
                riskEventMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RiskEventVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toEventVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    public RiskEventVO getEventDetail(
            Long eventId) {

        getCurrentEnabledAdmin();

        RiskEvent event =
                getExistingEvent(
                        eventId
                );

        return toEventVO(event);
    }

    // =========================================================
    // 第 6 批：风控统计
    // =========================================================

    @Override
    public RiskStatisticsVO getStatistics(
            RiskStatisticsQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizeStatisticsQuery(
                queryDTO
        );

        String queryHash =
                buildRequestHash(
                        Map.of(
                                "beginTime",
                                defaultString(
                                        queryDTO.getBeginTime()
                                ),
                                "endTime",
                                defaultString(
                                        queryDTO.getEndTime()
                                ),
                                "userId",
                                queryDTO.getUserId() == null
                                        ? 0L
                                        : queryDTO.getUserId(),
                                "runnerId",
                                queryDTO.getRunnerId() == null
                                        ? 0L
                                        : queryDTO.getRunnerId(),
                                "deviceFingerprint",
                                defaultString(
                                        queryDTO.getDeviceFingerprint()
                                )
                        )
                );

        RiskStatisticsVO cached =
                riskCacheService.getStatistics(
                        DEFAULT_SCHOOL_ID,
                        DEFAULT_CAMPUS_ID,
                        queryHash
                );

        if (cached != null) {
            return cached;
        }

        RiskStatisticsVO statistics =
                doBuildStatistics(queryDTO);

        riskCacheService.putStatistics(
                DEFAULT_SCHOOL_ID,
                DEFAULT_CAMPUS_ID,
                queryHash,
                statistics
        );

        return statistics;
    }

    private RiskStatisticsVO doBuildStatistics(
            RiskStatisticsQueryDTO queryDTO) {

        Long eventCount =
                riskEventMapper.selectCount(
                        buildEventStatisticWrapper(
                                queryDTO,
                                null,
                                null
                        )
                );

        Long pendingEventCount =
                riskEventMapper.selectCount(
                        buildEventStatisticWrapper(
                                queryDTO,
                                RiskEventStatusEnum
                                        .PENDING
                                        .getCode(),
                                null
                        )
                );

        Long highRiskEventCount =
                riskEventMapper.selectCount(
                        buildEventStatisticWrapper(
                                queryDTO,
                                null,
                                RiskLevelEnum.HIGH.getCode()
                        )
                );

        Long caseCount =
                riskCaseMapper.selectCount(
                        buildCaseStatisticWrapper(
                                queryDTO,
                                null
                        )
                );

        Long pendingCaseCount =
                riskCaseMapper.selectCount(
                        buildCaseStatisticWrapper(
                                queryDTO,
                                RiskCaseStatusEnum
                                        .WAIT_HANDLE
                                        .getCode()
                        )
                );

        Long activeBlacklistCount =
                riskBlacklistMapper.selectCount(
                        new LambdaQueryWrapper<RiskBlacklist>()
                                .eq(
                                        RiskBlacklist::getBlacklistStatus,
                                        RiskBlacklistStatusEnum
                                                .ACTIVE
                                                .getCode()
                                )
                );

        Long pendingAppealCount =
                riskAppealMapper.selectCount(
                        new LambdaQueryWrapper<RiskAppeal>()
                                .eq(
                                        RiskAppeal::getAppealStatus,
                                        RiskAppealStatusEnum
                                                .PENDING
                                                .getCode()
                                )
                );

        Long deviceContextCount =
                riskDeviceContextMapper.selectCount(
                        buildDeviceContextStatisticWrapper(
                                queryDTO
                        )
                );

        List<RiskEvent> eventList =
                riskEventMapper.selectList(
                        buildEventStatisticWrapper(
                                queryDTO,
                                null,
                                null
                        )
                );

        List<RiskCase> caseList =
                riskCaseMapper.selectList(
                        buildCaseStatisticWrapper(
                                queryDTO,
                                null
                        )
                );

        List<RiskStatisticsVO.StatItem> riskLevelStats =
                eventList
                        .stream()
                        .collect(
                                Collectors.groupingBy(
                                        item -> String.valueOf(
                                                item.getRiskLevel()
                                        ),
                                        Collectors.counting()
                                )
                        )
                        .entrySet()
                        .stream()
                        .map(entry -> RiskStatisticsVO.StatItem
                                .builder()
                                .key(entry.getKey())
                                .name(
                                        RiskLevelEnum.getDesc(
                                                Integer.valueOf(
                                                        entry.getKey()
                                                )
                                        )
                                )
                                .count(entry.getValue())
                                .build())
                        .toList();

        List<RiskStatisticsVO.StatItem> eventTypeStats =
                eventList
                        .stream()
                        .collect(
                                Collectors.groupingBy(
                                        RiskEvent::getEventType,
                                        Collectors.counting()
                                )
                        )
                        .entrySet()
                        .stream()
                        .map(entry -> RiskStatisticsVO.StatItem
                                .builder()
                                .key(entry.getKey())
                                .name(entry.getKey())
                                .count(entry.getValue())
                                .build())
                        .toList();

        List<RiskStatisticsVO.StatItem> caseStatusStats =
                caseList
                        .stream()
                        .collect(
                                Collectors.groupingBy(
                                        item -> String.valueOf(
                                                item.getCaseStatus()
                                        ),
                                        Collectors.counting()
                                )
                        )
                        .entrySet()
                        .stream()
                        .map(entry -> RiskStatisticsVO.StatItem
                                .builder()
                                .key(entry.getKey())
                                .name(
                                        RiskCaseStatusEnum.getDesc(
                                                Integer.valueOf(
                                                        entry.getKey()
                                                )
                                        )
                                )
                                .count(entry.getValue())
                                .build())
                        .toList();

        return RiskStatisticsVO
                .builder()
                .beginTime(queryDTO.getBeginTime())
                .endTime(queryDTO.getEndTime())
                .eventCount(eventCount)
                .pendingEventCount(pendingEventCount)
                .highRiskEventCount(highRiskEventCount)
                .caseCount(caseCount)
                .pendingCaseCount(pendingCaseCount)
                .activeBlacklistCount(activeBlacklistCount)
                .pendingAppealCount(pendingAppealCount)
                .deviceContextCount(deviceContextCount)
                .riskLevelStats(riskLevelStats)
                .eventTypeStats(eventTypeStats)
                .caseStatusStats(caseStatusStats)
                .build();
    }

    // =========================================================
    // 辅助：案件处理创建风险名单
    // =========================================================

    private RiskBlacklist createBlacklistFromCase(
            RiskCase riskCase,
            RiskCaseHandleDTO handleDTO,
            AdminUser adminUser) {

        Integer blacklistSubjectType;
        String subjectValue;

        Long userId = riskCase.getUserId();
        Long runnerId = riskCase.getRunnerId();
        String deviceFingerprint =
                riskCase.getDeviceFingerprint();

        if (RiskSubjectTypeEnum.USER
                .getCode()
                .equals(riskCase.getSubjectType())
                && userId != null) {

            blacklistSubjectType =
                    RiskBlacklistSubjectTypeEnum
                            .USER
                            .getCode();
            subjectValue =
                    String.valueOf(userId);

        } else if (RiskSubjectTypeEnum.RUNNER
                .getCode()
                .equals(riskCase.getSubjectType())
                && runnerId != null) {

            blacklistSubjectType =
                    RiskBlacklistSubjectTypeEnum
                            .RUNNER
                            .getCode();
            subjectValue =
                    String.valueOf(runnerId);

        } else if (RiskSubjectTypeEnum.DEVICE
                .getCode()
                .equals(riskCase.getSubjectType())
                && StringUtils.hasText(deviceFingerprint)) {

            blacklistSubjectType =
                    RiskBlacklistSubjectTypeEnum
                            .DEVICE
                            .getCode();
            subjectValue =
                    deviceFingerprint;

        } else if (RiskSubjectTypeEnum.ORDER
                .getCode()
                .equals(riskCase.getSubjectType())
                && userId != null) {

            /*
             * 如果案件主体是订单，一般最终限制的是下单用户。
             */
            blacklistSubjectType =
                    RiskBlacklistSubjectTypeEnum
                            .USER
                            .getCode();
            subjectValue =
                    String.valueOf(userId);

        } else {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID,
                    "当前案件缺少可加入风险名单的主体"
            );
        }

        String activeKey =
                riskRedisKeyBuilder
                        .buildBlacklistActiveKey(
                                blacklistSubjectType,
                                subjectValue
                        );

        RiskBlacklist existing =
                riskBlacklistMapper
                        .selectActiveByActiveKeyForUpdate(
                                activeKey
                        );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {
            return existing;
        }

        LocalDateTime now =
                LocalDateTime.now();

        RiskBlacklist blacklist =
                new RiskBlacklist();

        blacklist.setSchoolId(riskCase.getSchoolId());
        blacklist.setCampusId(riskCase.getCampusId());
        blacklist.setBlacklistNo(
                RiskNoGenerator.blacklistNo()
        );

        blacklist.setSubjectType(
                blacklistSubjectType
        );
        blacklist.setSubjectId(
                parseLongQuietly(subjectValue)
        );
        blacklist.setSubjectValue(subjectValue);

        fillBlacklistSubjectFields(
                blacklist,
                blacklistSubjectType,
                subjectValue,
                userId,
                runnerId,
                deviceFingerprint,
                null
        );

        blacklist.setBlacklistLevel(
                handleDTO.getBlacklistLevel() == null
                        ? RiskBlacklistLevelEnum
                        .LIMIT
                        .getCode()
                        : handleDTO.getBlacklistLevel()
        );

        blacklist.setBlacklistStatus(
                RiskBlacklistStatusEnum
                        .ACTIVE
                        .getCode()
        );
        blacklist.setReasonType("RISK_CASE");
        blacklist.setReasonText(
                "风控案件处理加入风险名单："
                        + handleDTO.getHandleResult()
        );

        blacklist.setSourceType(
                RiskBlacklistSourceTypeEnum
                        .RISK_CASE
                        .getCode()
        );
        blacklist.setSourceCaseId(
                riskCase.getId()
        );
        blacklist.setSourceEventId(
                riskCase.getSourceEventId()
        );
        blacklist.setEffectiveTime(now);
        blacklist.setExpireTime(
                handleDTO.getBlacklistExpireTime()
        );
        blacklist.setActiveKey(activeKey);
        blacklist.setVersion(0);
        blacklist.setCreateUser(
                adminUser.getId()
        );
        blacklist.setUpdateUser(
                adminUser.getId()
        );
        blacklist.setDeleted(NOT_DELETED);

        int rows =
                riskBlacklistMapper.insert(
                        blacklist
                );

        if (rows != 1
                || blacklist.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "案件处理创建风险名单失败"
            );
        }

        riskCacheService.putActiveBlacklist(
                activeKey,
                blacklist
        );

        return blacklist;
    }

    private void markSourceEventProcessed(
            RiskCase riskCase,
            Long operatorId) {

        if (riskCase.getSourceEventId() == null) {
            return;
        }

        RiskEvent event =
                riskEventMapper.selectByIdForUpdate(
                        riskCase.getSourceEventId()
                );

        if (event == null
                || isDeleted(event.getDeleted())) {
            return;
        }

        if (RiskEventStatusEnum.PROCESSED
                .getCode()
                .equals(event.getEventStatus())) {
            return;
        }

        LocalDateTime now =
                LocalDateTime.now();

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
                        .PROCESSED
                        .getCode()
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
                operatorId == null
                        ? SYSTEM_OPERATOR_ID
                        : operatorId
        );
        wrapper.setSql(
                "version = version + 1"
        );

        riskEventMapper.update(
                null,
                wrapper
        );
    }

    private void saveCaseLog(
            RiskCase riskCase,
            String actionType,
            Integer fromStatus,
            Integer toStatus,
            Integer operatorType,
            Long operatorId,
            String actionDesc,
            Map<String, Object> actionDetail) {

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
                actionType
        );
        log.setFromStatus(
                fromStatus
        );
        log.setToStatus(
                toStatus
        );
        log.setOperatorType(
                operatorType
        );
        log.setOperatorId(
                operatorId == null
                        ? SYSTEM_OPERATOR_ID
                        : operatorId
        );
        log.setActionDesc(
                actionDesc
        );
        log.setActionDetail(
                toJson(actionDetail)
        );
        log.setCreateUser(
                operatorId == null
                        ? SYSTEM_OPERATOR_ID
                        : operatorId
        );
        log.setUpdateUser(
                operatorId == null
                        ? SYSTEM_OPERATOR_ID
                        : operatorId
        );
        log.setDeleted(NOT_DELETED);

        int rows =
                riskCaseLogMapper.insert(
                        log
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_LOG_SAVE_FAILED
            );
        }
    }

    // =========================================================
    // 查询统计 wrapper
    // =========================================================

    private LambdaQueryWrapper<RiskEvent> buildEventStatisticWrapper(
            RiskStatisticsQueryDTO queryDTO,
            Integer eventStatus,
            Integer minRiskLevel) {

        LambdaQueryWrapper<RiskEvent> wrapper =
                new LambdaQueryWrapper<>();

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskEvent::getOccurTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskEvent::getOccurTime,
                    queryDTO.getEndTime()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskEvent::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RiskEvent::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskEvent::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        if (eventStatus != null) {
            wrapper.eq(
                    RiskEvent::getEventStatus,
                    eventStatus
            );
        }

        if (minRiskLevel != null) {
            wrapper.ge(
                    RiskEvent::getRiskLevel,
                    minRiskLevel
            );
        }

        return wrapper;
    }

    private LambdaQueryWrapper<RiskCase> buildCaseStatisticWrapper(
            RiskStatisticsQueryDTO queryDTO,
            Integer caseStatus) {

        LambdaQueryWrapper<RiskCase> wrapper =
                new LambdaQueryWrapper<>();

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskCase::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskCase::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskCase::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    RiskCase::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskCase::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        if (caseStatus != null) {
            wrapper.eq(
                    RiskCase::getCaseStatus,
                    caseStatus
            );
        }

        return wrapper;
    }

    private LambdaQueryWrapper<RiskDeviceContext> buildDeviceContextStatisticWrapper(
            RiskStatisticsQueryDTO queryDTO) {

        LambdaQueryWrapper<RiskDeviceContext> wrapper =
                new LambdaQueryWrapper<>();

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RiskDeviceContext::getReportTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RiskDeviceContext::getReportTime,
                    queryDTO.getEndTime()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RiskDeviceContext::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (StringUtils.hasText(queryDTO.getDeviceFingerprint())) {
            wrapper.eq(
                    RiskDeviceContext::getDeviceFingerprint,
                    queryDTO.getDeviceFingerprint().trim()
            );
        }

        return wrapper;
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private RiskBlacklistVO toBlacklistVO(
            RiskBlacklist item) {

        if (item == null) {
            return null;
        }

        return RiskBlacklistVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .blacklistNo(item.getBlacklistNo())
                .subjectType(item.getSubjectType())
                .subjectTypeName(
                        RiskBlacklistSubjectTypeEnum.getDesc(
                                item.getSubjectType()
                        )
                )
                .subjectId(item.getSubjectId())
                .subjectValue(item.getSubjectValue())
                .userId(item.getUserId())
                .runnerId(item.getRunnerId())
                .deviceFingerprint(item.getDeviceFingerprint())
                .phone(item.getPhone())
                .blacklistLevel(item.getBlacklistLevel())
                .blacklistLevelName(
                        RiskBlacklistLevelEnum.getDesc(
                                item.getBlacklistLevel()
                        )
                )
                .blacklistStatus(item.getBlacklistStatus())
                .blacklistStatusName(
                        RiskBlacklistStatusEnum.getDesc(
                                item.getBlacklistStatus()
                        )
                )
                .reasonType(item.getReasonType())
                .reasonText(item.getReasonText())
                .sourceType(item.getSourceType())
                .sourceTypeName(
                        RiskBlacklistSourceTypeEnum.getDesc(
                                item.getSourceType()
                        )
                )
                .sourceCaseId(item.getSourceCaseId())
                .sourceEventId(item.getSourceEventId())
                .effectiveTime(item.getEffectiveTime())
                .expireTime(item.getExpireTime())
                .removeUser(item.getRemoveUser())
                .removeTime(item.getRemoveTime())
                .removeReason(item.getRemoveReason())
                .activeKey(item.getActiveKey())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private RiskRuleVO toRuleVO(
            RiskRule item) {

        if (item == null) {
            return null;
        }

        return RiskRuleVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .ruleCode(item.getRuleCode())
                .ruleName(item.getRuleName())
                .ruleCategory(item.getRuleCategory())
                .ruleCategoryName(
                        RiskRuleCategoryEnum.getDesc(
                                item.getRuleCategory()
                        )
                )
                .triggerEventType(item.getTriggerEventType())
                .triggerEventTypeName(
                        RiskTriggerEventTypeEnum.getDesc(
                                item.getTriggerEventType()
                        )
                )
                .riskLevel(item.getRiskLevel())
                .riskLevelName(
                        RiskLevelEnum.getDesc(
                                item.getRiskLevel()
                        )
                )
                .riskScore(item.getRiskScore())
                .ruleStatus(item.getRuleStatus())
                .ruleStatusName(
                        RiskRuleStatusEnum.getDesc(
                                item.getRuleStatus()
                        )
                )
                .conditionJson(item.getConditionJson())
                .actionJson(item.getActionJson())
                .autoCreateCase(item.getAutoCreateCase())
                .autoCreateCaseName(
                        Objects.equals(
                                item.getAutoCreateCase(),
                                1
                        )
                                ? "是"
                                : "否"
                )
                .casePriority(item.getCasePriority())
                .casePriorityName(
                        RiskCasePriorityEnum.getDesc(
                                item.getCasePriority()
                        )
                )
                .remark(item.getRemark())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private RiskEventVO toEventVO(
            RiskEvent item) {

        if (item == null) {
            return null;
        }

        return RiskEventVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .eventNo(item.getEventNo())
                .eventType(item.getEventType())
                .eventTypeName(
                        RiskTriggerEventTypeEnum.getDesc(
                                item.getEventType()
                        )
                )
                .eventName(item.getEventName())
                .subjectType(item.getSubjectType())
                .subjectTypeName(
                        RiskSubjectTypeEnum.getDesc(
                                item.getSubjectType()
                        )
                )
                .userId(item.getUserId())
                .runnerId(item.getRunnerId())
                .orderId(item.getOrderId())
                .orderNo(item.getOrderNo())
                .paymentId(item.getPaymentId())
                .refundId(item.getRefundId())
                .complaintId(item.getComplaintId())
                .deviceFingerprint(item.getDeviceFingerprint())
                .clientIp(item.getClientIp())
                .riskLevel(item.getRiskLevel())
                .riskLevelName(
                        RiskLevelEnum.getDesc(
                                item.getRiskLevel()
                        )
                )
                .riskScore(item.getRiskScore())
                .ruleId(item.getRuleId())
                .ruleCode(item.getRuleCode())
                .ruleName(item.getRuleName())
                .eventStatus(item.getEventStatus())
                .eventStatusName(
                        RiskEventStatusEnum.getDesc(
                                item.getEventStatus()
                        )
                )
                .caseId(item.getCaseId())
                .eventContent(item.getEventContent())
                .evidenceJson(item.getEvidenceJson())
                .occurTime(item.getOccurTime())
                .processTime(item.getProcessTime())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private RiskCaseVO toCaseVO(
            RiskCase item) {

        if (item == null) {
            return null;
        }

        return RiskCaseVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .caseNo(item.getCaseNo())
                .sourceEventId(item.getSourceEventId())
                .sourceEventNo(item.getSourceEventNo())
                .subjectType(item.getSubjectType())
                .subjectTypeName(
                        RiskSubjectTypeEnum.getDesc(
                                item.getSubjectType()
                        )
                )
                .userId(item.getUserId())
                .runnerId(item.getRunnerId())
                .orderId(item.getOrderId())
                .orderNo(item.getOrderNo())
                .deviceFingerprint(item.getDeviceFingerprint())
                .caseTitle(item.getCaseTitle())
                .caseDesc(item.getCaseDesc())
                .riskLevel(item.getRiskLevel())
                .riskLevelName(
                        RiskLevelEnum.getDesc(
                                item.getRiskLevel()
                        )
                )
                .riskScore(item.getRiskScore())
                .casePriority(item.getCasePriority())
                .casePriorityName(
                        RiskCasePriorityEnum.getDesc(
                                item.getCasePriority()
                        )
                )
                .caseStatus(item.getCaseStatus())
                .caseStatusName(
                        RiskCaseStatusEnum.getDesc(
                                item.getCaseStatus()
                        )
                )
                .assignedAdminId(item.getAssignedAdminId())
                .assignedTime(item.getAssignedTime())
                .handleAdminId(item.getHandleAdminId())
                .handleTime(item.getHandleTime())
                .handleAction(item.getHandleAction())
                .handleActionName(
                        RiskCaseHandleActionEnum.getDesc(
                                item.getHandleAction()
                        )
                )
                .handleResult(item.getHandleResult())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private RiskCaseLogVO toCaseLogVO(
            RiskCaseLog item) {

        if (item == null) {
            return null;
        }

        return RiskCaseLogVO
                .builder()
                .id(item.getId())
                .caseId(item.getCaseId())
                .caseNo(item.getCaseNo())
                .actionType(item.getActionType())
                .actionTypeName(
                        RiskCaseLogActionTypeEnum.getDesc(
                                item.getActionType()
                        )
                )
                .fromStatus(item.getFromStatus())
                .fromStatusName(
                        RiskCaseStatusEnum.getDesc(
                                item.getFromStatus()
                        )
                )
                .toStatus(item.getToStatus())
                .toStatusName(
                        RiskCaseStatusEnum.getDesc(
                                item.getToStatus()
                        )
                )
                .operatorType(item.getOperatorType())
                .operatorTypeName(
                        RiskOperatorTypeEnum.getDesc(
                                item.getOperatorType()
                        )
                )
                .operatorId(item.getOperatorId())
                .actionDesc(item.getActionDesc())
                .actionDetail(item.getActionDetail())
                .createTime(item.getCreateTime())
                .build();
    }

    private RiskAppealVO toAppealVO(
            RiskAppeal item) {

        if (item == null) {
            return null;
        }

        return RiskAppealVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .appealNo(item.getAppealNo())
                .requestId(item.getRequestId())
                .userId(item.getUserId())
                .riskCaseId(item.getRiskCaseId())
                .riskCaseNo(item.getRiskCaseNo())
                .riskEventId(item.getRiskEventId())
                .riskEventNo(item.getRiskEventNo())
                .appealType(item.getAppealType())
                .appealReason(item.getAppealReason())
                .evidenceFileIds(item.getEvidenceFileIds())
                .appealStatus(item.getAppealStatus())
                .appealStatusName(
                        RiskAppealStatusEnum.getDesc(
                                item.getAppealStatus()
                        )
                )
                .handleAdminId(item.getHandleAdminId())
                .handleTime(item.getHandleTime())
                .handleResult(item.getHandleResult())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    // =========================================================
    // 校验和规范化
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long adminId =
                Long.valueOf(
                        loginId.toString()
                );

        AdminUser adminUser =
                adminUserMapper.selectById(
                        adminId
                );

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员账号已禁用"
            );
        }

        return adminUser;
    }

    private RiskCase getExistingCase(
            Long caseId) {

        validateId(
                caseId,
                "风控案件ID不合法"
        );

        RiskCase riskCase =
                riskCaseMapper.selectById(
                        caseId
                );

        if (riskCase == null
                || isDeleted(riskCase.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_NOT_FOUND
            );
        }

        return riskCase;
    }

    private RiskEvent getExistingEvent(
            Long eventId) {

        validateId(
                eventId,
                "风险事件ID不合法"
        );

        RiskEvent event =
                riskEventMapper.selectById(
                        eventId
                );

        if (event == null
                || isDeleted(event.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_EVENT_NOT_FOUND
            );
        }

        return event;
    }

    private void normalizeCreateBlacklistDTO(
            RiskBlacklistCreateDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setSubjectValue(
                trimToNull(dto.getSubjectValue())
        );
        dto.setDeviceFingerprint(
                trimToNull(dto.getDeviceFingerprint())
        );
        dto.setPhone(
                trimToNull(dto.getPhone())
        );
        dto.setReasonType(
                trimToNull(dto.getReasonType())
        );
        dto.setReasonText(
                trimToNull(dto.getReasonText())
        );
    }

    private void validateCreateBlacklistDTO(
            RiskBlacklistCreateDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (!RiskBlacklistSubjectTypeEnum.isValid(
                dto.getSubjectType())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID
            );
        }

        if (!StringUtils.hasText(
                dto.getSubjectValue())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID,
                    "风险主体值不能为空"
            );
        }

        if (!RiskBlacklistLevelEnum.isValid(
                dto.getBlacklistLevel())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID,
                    "风险名单等级不合法"
            );
        }

        if (!StringUtils.hasText(
                dto.getReasonText())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "原因说明不能为空"
            );
        }

        if (dto.getExpireTime() != null
                && !dto.getExpireTime()
                .isAfter(LocalDateTime.now())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "过期时间必须晚于当前时间"
            );
        }
    }

    private void normalizeRemoveBlacklistDTO(
            RiskBlacklistRemoveDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setRemoveReason(
                trimToNull(dto.getRemoveReason())
        );

        validateRequestId(
                dto.getRequestId()
        );

        if (!StringUtils.hasText(
                dto.getRemoveReason())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "移除原因不能为空"
            );
        }

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "version不能为空"
            );
        }
    }

    private void normalizeCreateRuleDTO(
            RiskRuleCreateDTO dto) {

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setRuleCode(trimToNull(dto.getRuleCode()));
        dto.setRuleName(trimToNull(dto.getRuleName()));
        dto.setRuleCategory(trimToNull(dto.getRuleCategory()));
        dto.setTriggerEventType(trimToNull(dto.getTriggerEventType()));
        dto.setConditionJson(trimToNull(dto.getConditionJson()));
        dto.setActionJson(trimToNull(dto.getActionJson()));
        dto.setRemark(trimToNull(dto.getRemark()));
    }

    private void validateCreateRuleDTO(
            RiskRuleCreateDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (!RiskRuleCategoryEnum.isValid(
                dto.getRuleCategory())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                    "规则分类不合法"
            );
        }

        if (!RiskTriggerEventTypeEnum.isValid(
                dto.getTriggerEventType())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                    "触发事件类型不合法"
            );
        }

        if (!RiskLevelEnum.isValid(
                dto.getRiskLevel())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                    "风险等级不合法"
            );
        }

        if (dto.getRiskScore() == null
                || dto.getRiskScore() < 0
                || dto.getRiskScore() > 100) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                    "风险分值必须在0到100之间"
            );
        }

        if (!RiskRuleStatusEnum.isValid(
                dto.getRuleStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_STATUS_NOT_ALLOWED
            );
        }

        if (!RiskCasePriorityEnum.isValid(
                dto.getCasePriority())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                    "案件优先级不合法"
            );
        }

        validateJson(
                dto.getConditionJson(),
                ErrorCodeEnum.RISK_RULE_CONDITION_INVALID,
                "规则条件JSON不合法"
        );

        validateJson(
                dto.getActionJson(),
                ErrorCodeEnum.RISK_RULE_ACTION_INVALID,
                "规则动作JSON不合法"
        );
    }

    private void normalizeUpdateRuleDTO(
            RiskRuleUpdateDTO dto) {

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setRuleName(trimToNull(dto.getRuleName()));
        dto.setRuleCategory(trimToNull(dto.getRuleCategory()));
        dto.setTriggerEventType(trimToNull(dto.getTriggerEventType()));
        dto.setConditionJson(trimToNull(dto.getConditionJson()));
        dto.setActionJson(trimToNull(dto.getActionJson()));
        dto.setRemark(trimToNull(dto.getRemark()));
    }

    private void validateUpdateRuleDTO(
            RiskRuleUpdateDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "version不能为空"
            );
        }

        RiskRuleCreateDTO temp =
                new RiskRuleCreateDTO();

        temp.setRequestId(dto.getRequestId());
        temp.setRuleCode("TEMP");
        temp.setRuleName(dto.getRuleName());
        temp.setRuleCategory(dto.getRuleCategory());
        temp.setTriggerEventType(dto.getTriggerEventType());
        temp.setRiskLevel(dto.getRiskLevel());
        temp.setRiskScore(dto.getRiskScore());
        temp.setRuleStatus(dto.getRuleStatus());
        temp.setConditionJson(dto.getConditionJson());
        temp.setActionJson(dto.getActionJson());
        temp.setAutoCreateCase(dto.getAutoCreateCase());
        temp.setCasePriority(dto.getCasePriority());
        temp.setRemark(dto.getRemark());

        validateCreateRuleDTO(temp);
    }

    private void normalizeDeleteRuleDTO(
            RiskRuleDeleteDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setDeleteReason(
                trimToNull(dto.getDeleteReason())
        );

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "version不能为空"
            );
        }
    }

    private void normalizeAssignDTO(
            RiskCaseAssignDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setAssignReason(
                trimToNull(dto.getAssignReason())
        );

        validateRequestId(
                dto.getRequestId()
        );

        if (dto.getAssignedAdminId() == null
                || dto.getAssignedAdminId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_ASSIGN_ADMIN_INVALID
            );
        }

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "version不能为空"
            );
        }
    }

    private void normalizeHandleDTO(
            RiskCaseHandleDTO dto) {

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setHandleAction(trimToNull(dto.getHandleAction()));
        dto.setHandleResult(trimToNull(dto.getHandleResult()));
    }

    private void validateHandleDTO(
            RiskCaseHandleDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (!RiskCaseHandleActionEnum.isValid(
                dto.getHandleAction())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_HANDLE_RESULT_INVALID,
                    "处理动作不合法"
            );
        }

        if (!StringUtils.hasText(
                dto.getHandleResult())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_HANDLE_RESULT_INVALID,
                    "处理结果不能为空"
            );
        }

        if ((Boolean.TRUE.equals(dto.getAddBlacklistFlag())
                || RiskCaseHandleActionEnum.BLACKLIST
                .getCode()
                .equals(dto.getHandleAction()))
                && dto.getBlacklistLevel() != null
                && !RiskBlacklistLevelEnum.isValid(
                dto.getBlacklistLevel())) {

            throw new BusinessException(
                    ErrorCodeEnum.RISK_BLACKLIST_SUBJECT_INVALID,
                    "风险名单等级不合法"
            );
        }

        if (dto.getBlacklistExpireTime() != null
                && !dto.getBlacklistExpireTime()
                .isAfter(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "风险名单过期时间必须晚于当前时间"
            );
        }

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "version不能为空"
            );
        }
    }

    private void normalizeStatisticsQuery(
            RiskStatisticsQueryDTO dto) {

        if (dto.getEndTime() == null) {
            dto.setEndTime(
                    LocalDateTime.now()
            );
        }

        if (dto.getBeginTime() == null) {
            dto.setBeginTime(
                    dto.getEndTime()
                            .minusDays(7)
            );
        }

        if (dto.getBeginTime()
                .isAfter(dto.getEndTime())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_STATISTICS_QUERY_INVALID,
                    "开始时间不能晚于结束时间"
            );
        }

        dto.setDeviceFingerprint(
                trimToNull(
                        dto.getDeviceFingerprint()
                )
        );
    }

    private void validateRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (requestId.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度不能超过64位"
            );
        }
    }

    private void validateId(
            Long id,
            String message) {

        if (id == null || id <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    message
            );
        }
    }

    private void validateJson(
            String json,
            ErrorCodeEnum errorCode,
            String message) {

        if (!StringUtils.hasText(json)) {
            throw new BusinessException(
                    errorCode,
                    message
            );
        }

        try {
            objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    errorCode,
                    message
            );
        }
    }

    // =========================================================
    // 其他工具
    // =========================================================

    private void fillBlacklistSubjectFields(
            RiskBlacklist blacklist,
            Integer subjectType,
            String subjectValue,
            Long userId,
            Long runnerId,
            String deviceFingerprint,
            String phone) {

        if (RiskBlacklistSubjectTypeEnum
                .USER
                .getCode()
                .equals(subjectType)) {

            Long parsedUserId =
                    userId != null
                            ? userId
                            : parseLongQuietly(subjectValue);

            blacklist.setUserId(parsedUserId);
            blacklist.setSubjectId(parsedUserId);

        } else if (RiskBlacklistSubjectTypeEnum
                .RUNNER
                .getCode()
                .equals(subjectType)) {

            Long parsedRunnerId =
                    runnerId != null
                            ? runnerId
                            : parseLongQuietly(subjectValue);

            blacklist.setRunnerId(parsedRunnerId);
            blacklist.setSubjectId(parsedRunnerId);

        } else if (RiskBlacklistSubjectTypeEnum
                .DEVICE
                .getCode()
                .equals(subjectType)) {

            blacklist.setDeviceFingerprint(
                    StringUtils.hasText(deviceFingerprint)
                            ? deviceFingerprint
                            : subjectValue
            );

        } else if (RiskBlacklistSubjectTypeEnum
                .PHONE
                .getCode()
                .equals(subjectType)) {

            blacklist.setPhone(
                    StringUtils.hasText(phone)
                            ? phone
                            : subjectValue
            );
        }
    }

    private Integer resolveCaseStatusAfterHandle(
            String handleAction) {

        if (RiskCaseHandleActionEnum.IGNORE
                .getCode()
                .equals(handleAction)) {
            return RiskCaseStatusEnum
                    .REJECTED
                    .getCode();
        }

        if (RiskCaseHandleActionEnum.CLOSE
                .getCode()
                .equals(handleAction)) {
            return RiskCaseStatusEnum
                    .CLOSED
                    .getCode();
        }

        return RiskCaseStatusEnum
                .HANDLED
                .getCode();
    }

    private void evictRuleCache(
            RiskRule rule) {

        if (rule == null) {
            return;
        }

        riskCacheService.evictActiveRules(
                rule.getSchoolId(),
                rule.getCampusId()
        );

        riskCacheService.evictActiveRulesByTriggerEventType(
                rule.getSchoolId(),
                rule.getCampusId(),
                rule.getTriggerEventType()
        );
    }

    /**
     * 构造请求参数 Map。
     *
     * 为什么不用 Map.of：
     * 1. Java 的 Map.of 最多只能传 10 对 key-value。
     * 2. 风控规则参数比较多，容易超过限制。
     * 3. Map.of 不允许 value 为 null，业务里有些字段可能为空。
     */
    private Map<String, Object> buildRequestMap(
            Object... keyValues) {

        if (keyValues == null
                || keyValues.length % 2 != 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要参数数量不合法"
            );
        }

        Map<String, Object> result =
                new TreeMap<>();

        for (int i = 0; i < keyValues.length; i += 2) {
            Object key =
                    keyValues[i];

            if (!(key instanceof String keyString)
                    || !StringUtils.hasText(keyString)) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "请求摘要参数key不合法"
                );
            }

            result.put(
                    keyString,
                    keyValues[i + 1]
            );
        }

        return result;
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(
                                    requestParams
                            )
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hashBytes =
                    digest.digest(
                            canonicalJson.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(hashBytes);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String toJson(
            Object value) {

        if (value == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(
                    value
            );
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private Long parseLongQuietly(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        try {
            return Long.valueOf(value);
        } catch (NumberFormatException exception) {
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

    private String defaultString(
            Object value) {

        return value == null
                ? ""
                : String.valueOf(value);
    }

    private Integer safeVersion(
            Integer version) {

        return version == null
                ? 0
                : version;
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private void normalizePage(
            RiskBlacklistPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    private void normalizePage(
            RiskCasePageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    private void normalizePage(
            RiskEventPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    private void normalizePage(
            RiskRulePageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }
}