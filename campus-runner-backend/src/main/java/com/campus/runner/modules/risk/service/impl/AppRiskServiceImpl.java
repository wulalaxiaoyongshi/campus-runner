package com.campus.runner.modules.risk.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.risk.cache.RiskCacheService;
import com.campus.runner.modules.risk.cache.RiskRedisKeyBuilder;
import com.campus.runner.modules.risk.config.RiskProperties;
import com.campus.runner.modules.risk.dto.RiskAppealCreateDTO;
import com.campus.runner.modules.risk.dto.RiskAppealPageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskDeviceContextReportDTO;
import com.campus.runner.modules.risk.entity.RiskAppeal;
import com.campus.runner.modules.risk.entity.RiskCase;
import com.campus.runner.modules.risk.entity.RiskCaseLog;
import com.campus.runner.modules.risk.entity.RiskDeviceContext;
import com.campus.runner.modules.risk.entity.RiskEvent;
import com.campus.runner.modules.risk.enums.RiskAppealStatusEnum;
import com.campus.runner.modules.risk.enums.RiskCaseLogActionTypeEnum;
import com.campus.runner.modules.risk.enums.RiskCaseStatusEnum;
import com.campus.runner.modules.risk.enums.RiskLevelEnum;
import com.campus.runner.modules.risk.enums.RiskOperatorTypeEnum;
import com.campus.runner.modules.risk.mapper.RiskAppealMapper;
import com.campus.runner.modules.risk.mapper.RiskCaseLogMapper;
import com.campus.runner.modules.risk.mapper.RiskCaseMapper;
import com.campus.runner.modules.risk.mapper.RiskDeviceContextMapper;
import com.campus.runner.modules.risk.mapper.RiskEventMapper;
import com.campus.runner.modules.risk.mq.message.RiskAnalyzeMessage;
import com.campus.runner.modules.risk.service.AppRiskService;
import com.campus.runner.modules.risk.support.RiskNoGenerator;
import com.campus.runner.modules.risk.vo.RiskAppealVO;
import com.campus.runner.modules.risk.vo.RiskDeviceContextVO;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * P09 小程序端风控 Service 实现。
 *
 * 覆盖小程序端 3 个接口：
 * 1. 提交风控申诉；
 * 2. 分页查询我的风控申诉；
 * 3. 上报设备上下文。
 *
 * 企业级处理：
 * 1. 写接口使用 IdempotentService 防重复提交。
 * 2. 申诉提交使用 Redis 短锁防止连续点击。
 * 3. 设备上下文上报使用 Redis 限频。
 * 4. 设备上下文落库后写 Outbox，后续由 MQ 异步分析。
 * 5. 查询申诉时只能查询当前登录用户自己的申诉。
 */
@Service
@RequiredArgsConstructor
public class AppRiskServiceImpl implements AppRiskService {

    private static final Long NOT_DELETED = 0L;

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Integer USER_STATUS_NORMAL = 1;

    private static final String APPEAL_CREATE_KEY_PREFIX =
            "RISK:APPEAL:CREATE:";

    private static final String DEVICE_CONTEXT_REPORT_KEY_PREFIX =
            "RISK:DEVICE_CONTEXT:REPORT:";

    private static final String OUTBOX_EVENT_TYPE_RISK_ANALYZE =
            "RISK_ANALYZE";

    private static final String OUTBOX_AGGREGATE_TYPE_DEVICE_CONTEXT =
            "RISK_DEVICE_CONTEXT";

    private static final String SOURCE_TYPE_DEVICE_CONTEXT =
            "DEVICE_CONTEXT";

    private final RiskAppealMapper riskAppealMapper;

    private final RiskCaseMapper riskCaseMapper;

    private final RiskEventMapper riskEventMapper;

    private final RiskCaseLogMapper riskCaseLogMapper;

    private final RiskDeviceContextMapper riskDeviceContextMapper;

    private final SysUserMapper sysUserMapper;

    private final IdempotentService idempotentService;

    private final RiskCacheService riskCacheService;

    private final RiskRedisKeyBuilder riskRedisKeyBuilder;

    private final RiskProperties riskProperties;

    private final OutboxEventCreateService outboxEventCreateService;

    private final ObjectMapper objectMapper;

    private final HttpServletRequest httpServletRequest;

    // =========================================================
    // 1. 提交风控申诉
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskAppealVO submitAppeal(
            RiskAppealCreateDTO createDTO) {

        SysUser currentUser =
                getCurrentNormalUser();

        normalizeAppealCreateDTO(createDTO);
        validateAppealCreateDTO(createDTO);

        String targetKey =
                riskRedisKeyBuilder.buildAppealTargetKey(
                        createDTO.getRiskCaseId(),
                        createDTO.getRiskEventId()
                );

        boolean lockSuccess =
                riskCacheService.tryAcquireAppealLock(
                        currentUser.getId(),
                        targetKey
                );

        if (!lockSuccess) {
            throw new BusinessException(
                    ErrorCodeEnum.TOO_MANY_REQUESTS,
                    "申诉提交过于频繁，请稍后再试"
            );
        }

        String idempotentKey =
                APPEAL_CREATE_KEY_PREFIX
                        + currentUser.getId()
                        + ":"
                        + createDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "RISK_APPEAL_CREATE",
                                "userId",
                                currentUser.getId(),
                                "riskCaseId",
                                createDTO.getRiskCaseId() == null
                                        ? 0L
                                        : createDTO.getRiskCaseId(),
                                "riskEventId",
                                createDTO.getRiskEventId() == null
                                        ? 0L
                                        : createDTO.getRiskEventId(),
                                "appealType",
                                createDTO.getAppealType(),
                                "appealReason",
                                createDTO.getAppealReason(),
                                "evidenceFileIds",
                                createDTO.getEvidenceFileIds() == null
                                        ? ""
                                        : createDTO.getEvidenceFileIds()
                        )
                );

        try {
            return idempotentService.execute(
                    idempotentKey,
                    IdempotentBizTypeEnum
                            .RISK_APPEAL_CREATE
                            .getCode(),
                    createDTO.getRiskCaseId() == null
                            ? createDTO.getRiskEventId()
                            : createDTO.getRiskCaseId(),
                    targetKey,
                    requestHash,
                    null,
                    currentUser.getId(),
                    RiskAppealVO.class,
                    () -> doSubmitAppeal(
                            currentUser,
                            createDTO
                    )
            );
        } catch (RuntimeException exception) {
            /*
             * 幂等或业务执行失败时，释放短锁，让用户可以修正参数后重试。
             */
            riskCacheService.evictAppealLock(
                    currentUser.getId(),
                    targetKey
            );
            throw exception;
        }
    }

    private RiskAppealVO doSubmitAppeal(
            SysUser currentUser,
            RiskAppealCreateDTO createDTO) {

        RiskCase riskCase = null;
        RiskEvent riskEvent = null;

        if (createDTO.getRiskCaseId() != null) {
            riskCase =
                    getAppealableCase(
                            createDTO.getRiskCaseId(),
                            currentUser.getId()
                    );
        }

        if (createDTO.getRiskEventId() != null) {
            riskEvent =
                    getAppealableEvent(
                            createDTO.getRiskEventId(),
                            currentUser.getId()
                    );
        }

        /*
         * 防止同一个用户对同一个案件重复提交处理中申诉。
         */
        if (riskCase != null) {
            RiskAppeal processing =
                    riskAppealMapper.selectProcessingByUserAndCase(
                            currentUser.getId(),
                            riskCase.getId()
                    );

            if (processing != null
                    && !isDeleted(processing.getDeleted())) {
                throw new BusinessException(
                        ErrorCodeEnum.RISK_APPEAL_DUPLICATED
                );
            }
        }

        if (riskEvent != null) {
            LambdaQueryWrapper<RiskAppeal> wrapper =
                    new LambdaQueryWrapper<>();

            wrapper.eq(
                    RiskAppeal::getUserId,
                    currentUser.getId()
            );
            wrapper.eq(
                    RiskAppeal::getRiskEventId,
                    riskEvent.getId()
            );
            wrapper.in(
                    RiskAppeal::getAppealStatus,
                    RiskAppealStatusEnum.PENDING.getCode(),
                    RiskAppealStatusEnum.HANDLING.getCode()
            );

            RiskAppeal processing =
                    riskAppealMapper.selectOne(wrapper);

            if (processing != null
                    && !isDeleted(processing.getDeleted())) {
                throw new BusinessException(
                        ErrorCodeEnum.RISK_APPEAL_DUPLICATED
                );
            }
        }

        LocalDateTime now =
                LocalDateTime.now();

        RiskAppeal appeal =
                new RiskAppeal();

        appeal.setSchoolId(
                currentUser.getSchoolId() == null
                        ? DEFAULT_SCHOOL_ID
                        : currentUser.getSchoolId()
        );
        appeal.setCampusId(
                currentUser.getCampusId() == null
                        ? DEFAULT_CAMPUS_ID
                        : currentUser.getCampusId()
        );

        appeal.setAppealNo(
                RiskNoGenerator.appealNo()
        );
        appeal.setRequestId(
                createDTO.getRequestId()
        );
        appeal.setUserId(
                currentUser.getId()
        );

        appeal.setRiskCaseId(
                riskCase == null
                        ? null
                        : riskCase.getId()
        );
        appeal.setRiskCaseNo(
                riskCase == null
                        ? null
                        : riskCase.getCaseNo()
        );

        appeal.setRiskEventId(
                riskEvent == null
                        ? null
                        : riskEvent.getId()
        );
        appeal.setRiskEventNo(
                riskEvent == null
                        ? null
                        : riskEvent.getEventNo()
        );

        appeal.setAppealType(
                createDTO.getAppealType()
        );
        appeal.setAppealReason(
                createDTO.getAppealReason()
        );
        appeal.setEvidenceFileIds(
                toJson(createDTO.getEvidenceFileIds())
        );

        appeal.setAppealStatus(
                RiskAppealStatusEnum
                        .PENDING
                        .getCode()
        );
        appeal.setHandleAdminId(null);
        appeal.setHandleTime(null);
        appeal.setHandleResult(null);

        appeal.setVersion(0);
        appeal.setCreateUser(
                currentUser.getId()
        );
        appeal.setUpdateUser(
                currentUser.getId()
        );
        appeal.setDeleted(NOT_DELETED);

        int rows =
                riskAppealMapper.insert(
                        appeal
                );

        if (rows != 1
                || appeal.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "风控申诉提交失败"
            );
        }

        /*
         * 如果申诉关联了风控案件，则写案件日志。
         */
        if (riskCase != null) {
            saveCaseAppealLog(
                    riskCase,
                    appeal,
                    currentUser.getId()
            );
        }

        return toAppealVO(appeal);
    }

    // =========================================================
    // 2. 分页查询我的风控申诉
    // =========================================================

    @Override
    public PageResult<RiskAppealVO> pageMyAppeals(
            RiskAppealPageQueryDTO queryDTO) {

        SysUser currentUser =
                getCurrentNormalUser();

        normalizeAppealPageQuery(
                queryDTO
        );

        LambdaQueryWrapper<RiskAppeal> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RiskAppeal::getUserId,
                currentUser.getId()
        );

        if (queryDTO.getAppealStatus() != null) {
            wrapper.eq(
                    RiskAppeal::getAppealStatus,
                    queryDTO.getAppealStatus()
            );
        }

        wrapper.orderByDesc(
                RiskAppeal::getCreateTime
        );
        wrapper.orderByDesc(
                RiskAppeal::getId
        );

        Page<RiskAppeal> page =
                riskAppealMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RiskAppealVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAppealVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 3. 上报设备上下文
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RiskDeviceContextVO reportDeviceContext(
            RiskDeviceContextReportDTO reportDTO) {

        SysUser currentUser = getCurrentNormalUser();

        normalizeDeviceContextReportDTO(reportDTO);
        validateDeviceContextReportDTO(reportDTO);

        boolean lockSuccess =
                riskCacheService.tryAcquireDeviceContextReportLock(
                        currentUser.getId(),
                        reportDTO.getDeviceFingerprint()
                );

        if (!lockSuccess) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_DEVICE_CONTEXT_TOO_FREQUENT
            );
        }

        String idempotentKey =
                DEVICE_CONTEXT_REPORT_KEY_PREFIX
                        + currentUser.getId()
                        + ":"
                        + reportDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "RISK_DEVICE_CONTEXT_REPORT",
                                "userId",
                                currentUser.getId(),
                                "deviceFingerprint",
                                reportDTO.getDeviceFingerprint(),
                                "deviceModel",
                                defaultString(reportDTO.getDeviceModel()),
                                "systemVersion",
                                defaultString(reportDTO.getSystemVersion()),
                                "appVersion",
                                defaultString(reportDTO.getAppVersion()),
                                "platform",
                                defaultString(reportDTO.getPlatform()),
                                "networkType",
                                defaultString(reportDTO.getNetworkType()),
                                "emulatorFlag",
                                safeInteger(reportDTO.getEmulatorFlag()),
                                "proxyFlag",
                                safeInteger(reportDTO.getProxyFlag()),
                                "rootFlag",
                                safeInteger(reportDTO.getRootFlag())
                        )
                );

        try {
            return idempotentService.execute(
                    idempotentKey,
                    IdempotentBizTypeEnum
                            .RISK_DEVICE_CONTEXT_REPORT
                            .getCode(),
                    currentUser.getId(),
                    reportDTO.getDeviceFingerprint(),
                    requestHash,
                    null,
                    currentUser.getId(),
                    RiskDeviceContextVO.class,
                    () -> doReportDeviceContext(
                            currentUser,
                            reportDTO
                    )
            );
        } catch (RuntimeException exception) {
            /*
             * 如果业务失败，释放限频锁，允许用户稍后重新上报。
             */
            riskCacheService.evictDeviceContextReportLock(
                    currentUser.getId(),
                    reportDTO.getDeviceFingerprint()
            );
            throw exception;
        }
    }

    private RiskDeviceContextVO doReportDeviceContext(
            SysUser currentUser,
            RiskDeviceContextReportDTO reportDTO) {

        LocalDateTime now =
                LocalDateTime.now();

        RiskDeviceContext context =
                new RiskDeviceContext();

        context.setSchoolId(
                currentUser.getSchoolId() == null
                        ? DEFAULT_SCHOOL_ID
                        : currentUser.getSchoolId()
        );
        context.setCampusId(
                currentUser.getCampusId() == null
                        ? DEFAULT_CAMPUS_ID
                        : currentUser.getCampusId()
        );

        context.setContextNo(
                RiskNoGenerator.deviceContextNo()
        );
        context.setRequestId(
                reportDTO.getRequestId()
        );
        context.setUserId(
                currentUser.getId()
        );

        context.setDeviceFingerprint(
                reportDTO.getDeviceFingerprint()
        );
        context.setDeviceModel(
                reportDTO.getDeviceModel()
        );
        context.setSystemVersion(
                reportDTO.getSystemVersion()
        );
        context.setAppVersion(
                reportDTO.getAppVersion()
        );
        context.setPlatform(
                reportDTO.getPlatform()
        );
        context.setNetworkType(
                reportDTO.getNetworkType()
        );

        context.setClientIp(
                getClientIp()
        );

        context.setLatitude(
                reportDTO.getLatitude()
        );
        context.setLongitude(
                reportDTO.getLongitude()
        );

        context.setEmulatorFlag(
                safeFlag(reportDTO.getEmulatorFlag())
        );
        context.setProxyFlag(
                safeFlag(reportDTO.getProxyFlag())
        );
        context.setRootFlag(
                safeFlag(reportDTO.getRootFlag())
        );

        int riskScore =
                calculateDeviceRiskScore(reportDTO);

        context.setRiskScore(riskScore);
        context.setRiskLevel(
                calculateRiskLevel(riskScore)
        );

        context.setRawJson(
                reportDTO.getRawJson()
        );
        context.setReportTime(now);

        context.setVersion(0);
        context.setCreateUser(
                currentUser.getId()
        );
        context.setUpdateUser(
                currentUser.getId()
        );
        context.setDeleted(NOT_DELETED);

        int rows =
                riskDeviceContextMapper.insert(
                        context
                );

        if (rows != 1
                || context.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "设备上下文保存失败"
            );
        }

        riskCacheService.putLatestDeviceContextByUser(
                currentUser.getId(),
                context
        );

        riskCacheService.putLatestDeviceContextByFingerprint(
                context.getDeviceFingerprint(),
                context
        );

        createRiskAnalyzeOutbox(
                context,
                currentUser
        );

        return toDeviceContextVO(context);
    }

    // =========================================================
    // Outbox：设备上下文上报后触发异步风控分析
    // =========================================================

    private void createRiskAnalyzeOutbox(
            RiskDeviceContext context,
            SysUser currentUser) {

        RiskAnalyzeMessage message =
                RiskAnalyzeMessage
                        .builder()
                        .sourceType(SOURCE_TYPE_DEVICE_CONTEXT)
                        .triggerEventType("DEVICE_CONTEXT_REPORTED")
                        .schoolId(context.getSchoolId())
                        .campusId(context.getCampusId())
                        .userId(currentUser.getId())
                        .runnerId(null)
                        .orderId(null)
                        .orderNo(null)
                        .paymentId(null)
                        .refundId(null)
                        .complaintId(null)
                        .deviceContextId(context.getId())
                        .deviceFingerprint(context.getDeviceFingerprint())
                        .clientIp(context.getClientIp())
                        .occurTime(context.getReportTime())
                        .payloadJson(context.getRawJson())
                        .build();

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(context.getSchoolId());
        command.setCampusId(context.getCampusId());

        command.setEventKey(
                RiskNoGenerator.outboxEventKey(
                        OUTBOX_AGGREGATE_TYPE_DEVICE_CONTEXT,
                        context.getId()
                )
        );

        command.setEventType(
                OUTBOX_EVENT_TYPE_RISK_ANALYZE
        );

        command.setAggregateType(
                OUTBOX_AGGREGATE_TYPE_DEVICE_CONTEXT
        );

        command.setAggregateId(
                context.getId()
        );

        command.setAggregateNo(
                context.getContextNo()
        );

        command.setMqTopic(
                riskProperties
                        .getMq()
                        .getAnalyzeTopic()
        );

        command.setMqTag(
                riskProperties
                        .getMq()
                        .getDeviceContextTag()
        );

        command.setMqKeys(
                "RISK_DEVICE_CONTEXT:"
                        + context.getId()
        );

        command.setPayload(message);

        command.setScheduledTime(
                LocalDateTime.now()
        );

        command.setMaxRetryCount(
                riskProperties
                        .getMq()
                        .getMaxPublishRetryCount()
        );

        command.setOperatorId(
                currentUser.getId()
        );

        outboxEventCreateService.createOrGetEvent(
                command
        );
    }

    // =========================================================
    // 申诉目标校验
    // =========================================================

    private RiskCase getAppealableCase(
            Long caseId,
            Long currentUserId) {

        if (caseId == null || caseId <= 0) {
            return null;
        }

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

        /*
         * 小程序端只能申诉和自己相关的风控案件。
         */
        boolean belongsToCurrentUser =
                currentUserId.equals(riskCase.getUserId())
                        || currentUserId.equals(riskCase.getRunnerId());

        if (!belongsToCurrentUser) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_APPEAL_FORBIDDEN
            );
        }

        if (RiskCaseStatusEnum.CLOSED
                .getCode()
                .equals(riskCase.getCaseStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_CASE_STATUS_NOT_ALLOWED,
                    "已关闭的风控案件不能申诉"
            );
        }

        return riskCase;
    }

    private RiskEvent getAppealableEvent(
            Long eventId,
            Long currentUserId) {

        if (eventId == null || eventId <= 0) {
            return null;
        }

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

        /*
         * 小程序端只能申诉和自己相关的风险事件。
         */
        boolean belongsToCurrentUser =
                currentUserId.equals(event.getUserId())
                        || currentUserId.equals(event.getRunnerId());

        if (!belongsToCurrentUser) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_APPEAL_FORBIDDEN
            );
        }

        return event;
    }

    private void saveCaseAppealLog(
            RiskCase riskCase,
            RiskAppeal appeal,
            Long userId) {

        RiskCaseLog log =
                new RiskCaseLog();

        log.setSchoolId(riskCase.getSchoolId());
        log.setCampusId(riskCase.getCampusId());
        log.setCaseId(riskCase.getId());
        log.setCaseNo(riskCase.getCaseNo());

        log.setActionType(
                RiskCaseLogActionTypeEnum
                        .APPEAL
                        .getCode()
        );

        log.setFromStatus(
                riskCase.getCaseStatus()
        );

        log.setToStatus(
                riskCase.getCaseStatus()
        );

        log.setOperatorType(
                RiskOperatorTypeEnum.USER.getCode()
        );

        log.setOperatorId(userId);

        log.setActionDesc(
                "用户提交风控申诉"
        );

        log.setActionDetail(
                toJson(
                        buildRequestMap(
                                "appealId",
                                appeal.getId(),
                                "appealNo",
                                appeal.getAppealNo(),
                                "appealType",
                                appeal.getAppealType(),
                                "appealReason",
                                appeal.getAppealReason()
                        )
                )
        );

        log.setCreateUser(userId);
        log.setUpdateUser(userId);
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
    // 当前用户
    // =========================================================

    private SysUser getCurrentNormalUser() {

        Object loginId =
                StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long userId =
                Long.valueOf(
                        loginId.toString()
                );

        SysUser user =
                sysUserMapper.selectById(
                        userId
                );

        if (user == null
                || isDeleted(user.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND
            );
        }

        if (!USER_STATUS_NORMAL.equals(
                user.getUserStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED
            );
        }

        return user;
    }

    // =========================================================
    // DTO 校验
    // =========================================================

    private void normalizeAppealCreateDTO(
            RiskAppealCreateDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setAppealType(
                trimToNull(dto.getAppealType())
        );
        dto.setAppealReason(
                trimToNull(dto.getAppealReason())
        );
    }

    private void validateAppealCreateDTO(
            RiskAppealCreateDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        boolean hasCase =
                dto.getRiskCaseId() != null
                        && dto.getRiskCaseId() > 0;

        boolean hasEvent =
                dto.getRiskEventId() != null
                        && dto.getRiskEventId() > 0;

        if (!hasCase && !hasEvent) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "风控案件ID和风险事件ID至少传一个"
            );
        }

        if (!StringUtils.hasText(dto.getAppealType())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉类型不能为空"
            );
        }

        if (dto.getAppealType().length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉类型长度不能超过64位"
            );
        }

        if (!StringUtils.hasText(dto.getAppealReason())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉原因不能为空"
            );
        }

        if (dto.getAppealReason().length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉原因长度不能超过1000位"
            );
        }

        if (dto.getEvidenceFileIds() != null
                && dto.getEvidenceFileIds().size() > 9) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "申诉证据最多上传9个文件"
            );
        }
    }

    private void normalizeAppealPageQuery(
            RiskAppealPageQueryDTO queryDTO) {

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

        if (queryDTO.getAppealStatus() != null
                && !RiskAppealStatusEnum.isValid(
                queryDTO.getAppealStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_APPEAL_STATUS_NOT_ALLOWED
            );
        }
    }

    private void normalizeDeviceContextReportDTO(
            RiskDeviceContextReportDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setDeviceFingerprint(
                trimToNull(dto.getDeviceFingerprint())
        );
        dto.setDeviceModel(
                trimToNull(dto.getDeviceModel())
        );
        dto.setSystemVersion(
                trimToNull(dto.getSystemVersion())
        );
        dto.setAppVersion(
                trimToNull(dto.getAppVersion())
        );
        dto.setPlatform(
                trimToNull(dto.getPlatform())
        );
        dto.setNetworkType(
                trimToNull(dto.getNetworkType())
        );
        dto.setRawJson(
                trimToNull(dto.getRawJson())
        );
    }

    private void validateDeviceContextReportDTO(
            RiskDeviceContextReportDTO dto) {

        validateRequestId(
                dto.getRequestId()
        );

        if (!StringUtils.hasText(
                dto.getDeviceFingerprint())) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_DEVICE_FINGERPRINT_INVALID
            );
        }

        if (dto.getDeviceFingerprint().length() > 128) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_DEVICE_FINGERPRINT_INVALID,
                    "设备指纹长度不能超过128位"
            );
        }

        validateMaxLength(
                dto.getDeviceModel(),
                128,
                "设备型号长度不能超过128位"
        );
        validateMaxLength(
                dto.getSystemVersion(),
                64,
                "系统版本长度不能超过64位"
        );
        validateMaxLength(
                dto.getAppVersion(),
                64,
                "应用版本长度不能超过64位"
        );
        validateMaxLength(
                dto.getPlatform(),
                64,
                "平台长度不能超过64位"
        );
        validateMaxLength(
                dto.getNetworkType(),
                64,
                "网络类型长度不能超过64位"
        );

        validateFlag(
                dto.getEmulatorFlag(),
                "模拟器标识不合法"
        );
        validateFlag(
                dto.getProxyFlag(),
                "代理网络标识不合法"
        );
        validateFlag(
                dto.getRootFlag(),
                "root标识不合法"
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

    private void validateMaxLength(
            String value,
            int maxLength,
            String message) {

        if (StringUtils.hasText(value)
                && value.length() > maxLength) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    message
            );
        }
    }

    private void validateFlag(
            Integer value,
            String message) {

        if (value == null) {
            return;
        }

        if (value != 0 && value != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.RISK_DEVICE_CONTEXT_INVALID,
                    message
            );
        }
    }

    // =========================================================
    // 设备风险评分
    // =========================================================

    private int calculateDeviceRiskScore(
            RiskDeviceContextReportDTO dto) {

        int score = 0;

        if (Integer.valueOf(1).equals(
                dto.getEmulatorFlag())) {
            score += 30;
        }

        if (Integer.valueOf(1).equals(
                dto.getProxyFlag())) {
            score += 25;
        }

        if (Integer.valueOf(1).equals(
                dto.getRootFlag())) {
            score += 25;
        }

        if (!StringUtils.hasText(
                dto.getDeviceModel())) {
            score += 5;
        }

        if (!StringUtils.hasText(
                dto.getSystemVersion())) {
            score += 5;
        }

        return Math.min(score, 100);
    }

    private Integer calculateRiskLevel(
            int score) {

        if (score >= 80) {
            return RiskLevelEnum.SERIOUS.getCode();
        }

        if (score >= 60) {
            return RiskLevelEnum.HIGH.getCode();
        }

        if (score >= 30) {
            return RiskLevelEnum.MEDIUM.getCode();
        }

        return RiskLevelEnum.LOW.getCode();
    }

    // =========================================================
    // VO 转换
    // =========================================================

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

    private RiskDeviceContextVO toDeviceContextVO(
            RiskDeviceContext item) {

        if (item == null) {
            return null;
        }

        return RiskDeviceContextVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .contextNo(item.getContextNo())
                .requestId(item.getRequestId())
                .userId(item.getUserId())
                .deviceFingerprint(item.getDeviceFingerprint())
                .deviceModel(item.getDeviceModel())
                .systemVersion(item.getSystemVersion())
                .appVersion(item.getAppVersion())
                .platform(item.getPlatform())
                .networkType(item.getNetworkType())
                .clientIp(item.getClientIp())
                .latitude(item.getLatitude())
                .longitude(item.getLongitude())
                .emulatorFlag(item.getEmulatorFlag())
                .emulatorFlagName(flagName(item.getEmulatorFlag()))
                .proxyFlag(item.getProxyFlag())
                .proxyFlagName(flagName(item.getProxyFlag()))
                .rootFlag(item.getRootFlag())
                .rootFlagName(flagName(item.getRootFlag()))
                .riskScore(item.getRiskScore())
                .riskLevel(item.getRiskLevel())
                .riskLevelName(
                        RiskLevelEnum.getDesc(
                                item.getRiskLevel()
                        )
                )
                .rawJson(item.getRawJson())
                .reportTime(item.getReportTime())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    // =========================================================
    // 工具方法
    // =========================================================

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
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "JSON序列化失败"
            );
        }
    }

    private String getClientIp() {

        String xForwardedFor =
                httpServletRequest.getHeader(
                        "X-Forwarded-For"
                );

        if (StringUtils.hasText(xForwardedFor)) {
            return xForwardedFor
                    .split(",")[0]
                    .trim();
        }

        String realIp =
                httpServletRequest.getHeader(
                        "X-Real-IP"
                );

        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }

        return httpServletRequest.getRemoteAddr();
    }

    private Integer safeFlag(
            Integer value) {

        return value == null
                ? 0
                : value;
    }

    private Integer safeInteger(
            Integer value) {

        return value == null
                ? 0
                : value;
    }

    private String flagName(
            Integer flag) {

        return Integer.valueOf(1).equals(flag)
                ? "是"
                : "否";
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

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}