package com.campus.runner.modules.dispatch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.dispatch.dto.*;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreContext;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreEngine;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreResult;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.dispatch.entity.DispatchTask;
import com.campus.runner.modules.dispatch.entity.DispatchTaskCandidate;
import com.campus.runner.modules.dispatch.enums.*;
import com.campus.runner.modules.dispatch.mapper.DispatchConfigMapper;
import com.campus.runner.modules.dispatch.mapper.DispatchTaskCandidateMapper;
import com.campus.runner.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.runner.modules.dispatch.outbox.DispatchOutboxEventWriter;
import com.campus.runner.modules.dispatch.service.AdminDispatchService;
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.dispatch.support.DispatchNoGenerator;
import com.campus.runner.modules.dispatch.vo.*;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderFundRecord;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.enums.*;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderFundRecordMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.realtime.entity.RunnerLocationLatest;
import com.campus.runner.modules.realtime.mapper.RunnerLocationLatestMapper;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 后台智能派单 Service 实现。
 *
 * 企业级关键点：
 * 1. 配置查询走 Redis 缓存。
 * 2. 配置修改使用 requestId 幂等 + version 乐观锁。
 * 3. 自动派单不直接发 MQ，而是写 outbox_event。
 * 4. 人工派单使用订单乐观锁，防止多个管理员同时分派。
 * 5. 候选跑腿员计算使用规则评分引擎。
 * 6. 派单成功后触发 ETA 重算。
 */
@Service
@RequiredArgsConstructor
public class AdminDispatchServiceImpl
        implements AdminDispatchService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer RUNNER_STATUS_NORMAL = 1;

    private static final Integer CAN_ACCEPT_ORDER = 1;

    private static final String CONFIG_UPDATE_KEY_PREFIX =
            "ADMIN_DISPATCH:CONFIG_UPDATE:";

    private static final String AUTO_DISPATCH_KEY_PREFIX =
            "ADMIN_DISPATCH:AUTO_START:";

    private static final String MANUAL_ASSIGN_KEY_PREFIX =
            "ADMIN_DISPATCH:MANUAL_ASSIGN:";

    private static final String TASK_RETRY_KEY_PREFIX =
            "ADMIN_DISPATCH:TASK_RETRY:";

    private final DispatchConfigMapper dispatchConfigMapper;

    private final DispatchTaskMapper dispatchTaskMapper;

    private final DispatchTaskCandidateMapper dispatchTaskCandidateMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final RunnerProfileMapper runnerProfileMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final CampusLocationDictMapper campusLocationDictMapper;

    private final OrderFundRecordMapper orderFundRecordMapper;

    private final OrderStatusLogMapper orderStatusLogMapper;

    private final DispatchCacheService dispatchCacheService;

    private final DispatchCandidateScoreEngine scoreEngine;

    private final DispatchOutboxEventWriter dispatchOutboxEventWriter;

    private final EtaRecalculateEventService etaRecalculateEventService;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;

    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    @Override
    @Transactional(readOnly = true)
    public DispatchConfigVO getConfig() {

        DispatchConfig config =
                getDispatchConfigWithCache(
                        defaultSchoolId,
                        defaultCampusId
                );

        return toConfigVO(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DispatchConfigVO updateConfig(
            DispatchConfigUpdateDTO updateDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeConfigUpdateDTO(updateDTO);
        validateConfigUpdateDTO(updateDTO);

        DispatchConfig current =
                getDispatchConfigFromDbOrThrow(
                        defaultSchoolId,
                        defaultCampusId
                );

        String requestHash =
                buildRequestHash(
                        buildConfigUpdateHashParams(
                                adminId,
                                current.getId(),
                                updateDTO
                        )
                );

        String idempotentKey =
                CONFIG_UPDATE_KEY_PREFIX
                        + adminId
                        + ":"
                        + updateDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .DISPATCH_CONFIG_UPDATE
                        .getCode(),
                current.getId(),
                String.valueOf(current.getId()),
                requestHash,
                null,
                adminId,
                DispatchConfigVO.class,
                () -> doUpdateConfig(
                        current,
                        updateDTO,
                        adminId
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DispatchOperationVO startAutoDispatch(
            Long orderId,
            DispatchAutoStartDTO startDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeAutoStartDTO(startDTO);
        validateRequestId(startDTO.getRequestId());

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation", "DISPATCH_AUTO_START",
                                "adminId", adminId,
                                "orderId", orderId,
                                "requestId", startDTO.getRequestId(),
                                "remark", defaultString(startDTO.getRemark())
                        )
                );

        String idempotentKey =
                AUTO_DISPATCH_KEY_PREFIX
                        + adminId
                        + ":"
                        + orderId
                        + ":"
                        + startDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .DISPATCH_AUTO_START
                        .getCode(),
                orderId,
                String.valueOf(orderId),
                requestHash,
                null,
                adminId,
                DispatchOperationVO.class,
                () -> doStartAutoDispatch(
                        orderId,
                        startDTO,
                        adminId
                )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DispatchCandidateListVO calculateCandidates(
            Long orderId,
            DispatchCandidateQueryDTO queryDTO) {

        normalizeCandidateQuery(queryDTO);

        CampusOrder order = getOrderOrThrow(orderId);

        validateOrderCanDispatch(order);

        Integer limit =
                queryDTO.getLimit();

        if (!Boolean.TRUE.equals(queryDTO.getRefresh())) {
            DispatchCandidateListVO cached =
                    dispatchCacheService.getCandidateList(
                            orderId,
                            limit
                    );

            if (cached != null) {
                cached.setFromCache(true);
                return cached;
            }
        }

        DispatchConfig config =
                getDispatchConfigWithCache(
                        actualSchoolId(order),
                        actualCampusId(order)
                );

        List<DispatchTaskCandidateVO> candidates =
                calculateCandidateVOs(
                        order,
                        config,
                        limit
                );

        DispatchCandidateListVO vo =
                new DispatchCandidateListVO();

        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTotal(candidates.size());
        vo.setFromCache(false);
        vo.setCandidates(candidates);

        dispatchCacheService.putCandidateList(
                orderId,
                limit,
                vo
        );

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DispatchOperationVO manualAssign(
            Long orderId,
            DispatchManualAssignDTO assignDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeManualAssignDTO(assignDTO);
        validateRequestId(assignDTO.getRequestId());

        if (assignDTO.getRunnerId() == null
                || assignDTO.getRunnerId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "runnerId不能为空"
            );
        }

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation", "DISPATCH_MANUAL_ASSIGN",
                                "adminId", adminId,
                                "orderId", orderId,
                                "runnerId", assignDTO.getRunnerId(),
                                "requestId", assignDTO.getRequestId(),
                                "assignReason", defaultString(assignDTO.getAssignReason())
                        )
                );

        String idempotentKey =
                MANUAL_ASSIGN_KEY_PREFIX
                        + adminId
                        + ":"
                        + orderId
                        + ":"
                        + assignDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .DISPATCH_MANUAL_ASSIGN
                        .getCode(),
                orderId,
                String.valueOf(orderId),
                requestHash,
                null,
                adminId,
                DispatchOperationVO.class,
                () -> doManualAssign(
                        orderId,
                        assignDTO,
                        adminId
                )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<DispatchTaskVO> pageTasks(
            DispatchTaskPageQueryDTO queryDTO) {

        normalizeTaskPageQuery(queryDTO);

        LambdaQueryWrapper<DispatchTask> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                DispatchTask::getDeleted,
                NOT_DELETED
        );

        wrapper.eq(
                DispatchTask::getSchoolId,
                defaultSchoolId
        );

        wrapper.eq(
                DispatchTask::getCampusId,
                defaultCampusId
        );

        if (StringUtils.hasText(queryDTO.getTaskNo())) {
            wrapper.eq(
                    DispatchTask::getTaskNo,
                    queryDTO.getTaskNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.eq(
                    DispatchTask::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getOrderId() != null) {
            wrapper.eq(
                    DispatchTask::getOrderId,
                    queryDTO.getOrderId()
            );
        }

        if (StringUtils.hasText(queryDTO.getDispatchType())) {
            wrapper.eq(
                    DispatchTask::getDispatchType,
                    queryDTO.getDispatchType()
            );
        }

        if (queryDTO.getTaskStatus() != null) {
            wrapper.eq(
                    DispatchTask::getTaskStatus,
                    queryDTO.getTaskStatus()
            );
        }

        if (queryDTO.getSelectedRunnerId() != null) {
            wrapper.eq(
                    DispatchTask::getSelectedRunnerId,
                    queryDTO.getSelectedRunnerId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    DispatchTask::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    DispatchTask::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                DispatchTask::getCreateTime
        );

        wrapper.orderByDesc(
                DispatchTask::getId
        );

        Page<DispatchTask> page =
                dispatchTaskMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<DispatchTaskVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toTaskVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public DispatchTaskDetailVO getTaskDetail(
            Long taskId) {

        DispatchTask task =
                getTaskOrThrow(taskId);

        List<DispatchTaskCandidateVO> candidates =
                dispatchTaskCandidateMapper
                        .selectByTaskIdOrderByScore(
                                task.getId()
                        )
                        .stream()
                        .map(this::toCandidateVO)
                        .toList();

        DispatchTaskDetailVO vo =
                new DispatchTaskDetailVO();

        vo.setTask(
                toTaskVO(task)
        );

        vo.setCandidates(candidates);

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public DispatchOperationVO retryTask(
            Long taskId,
            DispatchTaskRetryDTO retryDTO) {

        Long adminId =
                getCurrentAdminId();

        normalizeRetryDTO(retryDTO);
        validateRequestId(retryDTO.getRequestId());

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operation", "DISPATCH_TASK_RETRY",
                                "adminId", adminId,
                                "taskId", taskId,
                                "requestId", retryDTO.getRequestId(),
                                "retryReason", defaultString(retryDTO.getRetryReason())
                        )
                );

        String idempotentKey =
                TASK_RETRY_KEY_PREFIX
                        + adminId
                        + ":"
                        + taskId
                        + ":"
                        + retryDTO.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .DISPATCH_TASK_RETRY
                        .getCode(),
                taskId,
                String.valueOf(taskId),
                requestHash,
                null,
                adminId,
                DispatchOperationVO.class,
                () -> doRetryTask(
                        taskId,
                        retryDTO,
                        adminId
                )
        );
    }

    private DispatchConfigVO doUpdateConfig(
            DispatchConfig current,
            DispatchConfigUpdateDTO updateDTO,
            Long adminId) {

        if (!safeVersion(current.getVersion())
                .equals(updateDTO.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_CONCURRENT_CHANGED
            );
        }

        LambdaUpdateWrapper<DispatchConfig> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                DispatchConfig::getId,
                current.getId()
        );

        wrapper.eq(
                DispatchConfig::getVersion,
                updateDTO.getVersion()
        );

        wrapper.eq(
                DispatchConfig::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                DispatchConfig::getEnabled,
                updateDTO.getEnabled()
        );

        wrapper.set(
                DispatchConfig::getAutoDispatchEnabled,
                updateDTO.getAutoDispatchEnabled()
        );

        wrapper.set(
                DispatchConfig::getRecommendEnabled,
                updateDTO.getRecommendEnabled()
        );

        wrapper.set(
                DispatchConfig::getMaxCandidateCount,
                updateDTO.getMaxCandidateCount()
        );

        wrapper.set(
                DispatchConfig::getMaxDispatchDistanceMeters,
                updateDTO.getMaxDispatchDistanceMeters()
        );

        wrapper.set(
                DispatchConfig::getDispatchTimeoutSeconds,
                updateDTO.getDispatchTimeoutSeconds()
        );

        wrapper.set(
                DispatchConfig::getRecommendCacheSeconds,
                updateDTO.getRecommendCacheSeconds()
        );

        wrapper.set(
                DispatchConfig::getDistanceWeight,
                updateDTO.getDistanceWeight()
        );

        wrapper.set(
                DispatchConfig::getRatingWeight,
                updateDTO.getRatingWeight()
        );

        wrapper.set(
                DispatchConfig::getCreditWeight,
                updateDTO.getCreditWeight()
        );

        wrapper.set(
                DispatchConfig::getActivityWeight,
                updateDTO.getActivityWeight()
        );

        wrapper.set(
                DispatchConfig::getModelMode,
                updateDTO.getModelMode()
        );

        wrapper.set(
                DispatchConfig::getActiveModelVersion,
                updateDTO.getActiveModelVersion()
        );

        wrapper.set(
                DispatchConfig::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                dispatchConfigMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_CONCURRENT_CHANGED
            );
        }

        DispatchConfig updated =
                dispatchConfigMapper.selectById(
                        current.getId()
                );

        dispatchCacheService.evictConfig(
                updated.getSchoolId(),
                updated.getCampusId()
        );

        dispatchCacheService.putConfig(updated);

        return toConfigVO(updated);
    }

    private DispatchOperationVO doStartAutoDispatch(
            Long orderId,
            DispatchAutoStartDTO startDTO,
            Long adminId) {

        CampusOrder order =
                getOrderOrThrow(orderId);

        validateOrderCanDispatch(order);

        DispatchConfig config =
                getDispatchConfigWithCache(
                        actualSchoolId(order),
                        actualCampusId(order)
                );

        if (!DispatchEnabledStatusEnum.ENABLED
                .getCode()
                .equals(config.getEnabled())
                || !DispatchEnabledStatusEnum.ENABLED
                .getCode()
                .equals(config.getAutoDispatchEnabled())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_INVALID,
                    "智能派单或自动派单未启用"
            );
        }

        boolean locked =
                dispatchCacheService.tryAcquireDispatchLock(
                        order.getId()
                );

        if (!locked) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单正在派单中，请勿重复启动"
            );
        }

        DispatchTask task =
                createDispatchTask(
                        order,
                        DispatchTypeEnum.AUTO.getCode(),
                        DispatchTriggerSourceEnum.ADMIN.getCode(),
                        DispatchTaskStatusEnum.PENDING.getCode(),
                        startDTO.getRequestId(),
                        adminId
                );

        dispatchOutboxEventWriter.saveAutoDispatchEvent(
                task,
                adminId,
                startDTO.getRequestId()
        );

        DispatchTaskVO taskVO =
                toTaskVO(task);

        dispatchCacheService.putTaskProgress(taskVO);

        return toOperationVO(
                order,
                task,
                "自动派单任务已提交"
        );
    }

    private DispatchOperationVO doManualAssign(
            Long orderId,
            DispatchManualAssignDTO assignDTO,
            Long adminId) {

        CampusOrder order =
                getOrderOrThrow(orderId);

        validateOrderCanDispatch(order);

        RunnerProfile runner =
                getAvailableRunnerOrThrow(
                        assignDTO.getRunnerId(),
                        order
                );

        if (isRunnerBusy(runner.getUserId())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "跑腿员当前有进行中的订单，不能分派"
            );
        }

        DispatchTask task =
                createDispatchTask(
                        order,
                        DispatchTypeEnum.MANUAL.getCode(),
                        DispatchTriggerSourceEnum.ADMIN.getCode(),
                        DispatchTaskStatusEnum.SUCCESS.getCode(),
                        assignDTO.getRequestId(),
                        adminId
                );

        assignOrderToRunner(
                order,
                runner,
                adminId,
                "管理员人工派单：" + defaultString(assignDTO.getAssignReason())
        );

        CampusOrder updatedOrder =
                getOrderOrThrow(order.getId());

        saveSelectedCandidateIfPossible(
                task,
                updatedOrder,
                runner,
                adminId
        );

        LambdaUpdateWrapper<DispatchTask> taskWrapper =
                new LambdaUpdateWrapper<>();

        taskWrapper.eq(
                DispatchTask::getId,
                task.getId()
        );

        taskWrapper.eq(
                DispatchTask::getDeleted,
                NOT_DELETED
        );

        taskWrapper.set(
                DispatchTask::getSelectedRunnerId,
                runner.getUserId()
        );

        taskWrapper.set(
                DispatchTask::getSelectedRunnerName,
                runner.getRealName()
        );

        taskWrapper.set(
                DispatchTask::getCandidateCount,
                1
        );

        taskWrapper.set(
                DispatchTask::getFinishedAt,
                LocalDateTime.now()
        );

        taskWrapper.setSql(
                "version = version + 1"
        );

        dispatchTaskMapper.update(
                null,
                taskWrapper
        );

        DispatchTask updatedTask =
                dispatchTaskMapper.selectById(
                        task.getId()
                );

        /*
         * 派单后触发 ETA 重算。
         */
        etaRecalculateEventService.publishOrderAcceptedEvent(
                updatedOrder,
                adminId
        );

        /*
         * 派单成功后，联动推荐生命周期：
         * 1. 当前跑腿员推荐记录改为已接单。
         * 2. 其他跑腿员该订单推荐记录改为已过期。
         * 3. 清理推荐缓存和候选缓存。
         */
        dispatchRecommendationLifecycleService.afterOrderAssigned(
                updatedOrder.getId(),
                runner.getUserId()
        );

        return toOperationVO(
                updatedOrder,
                updatedTask,
                "人工派单成功"
        );
    }

    private DispatchOperationVO doRetryTask(
            Long taskId,
            DispatchTaskRetryDTO retryDTO,
            Long adminId) {

        DispatchTask task =
                dispatchTaskMapper.selectByIdForUpdate(
                        taskId
                );

        if (task == null || isDeleted(task.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_NOT_FOUND
            );
        }

        if (!DispatchTaskStatusEnum.canRetry(
                task.getTaskStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_STATUS_NOT_ALLOWED,
                    "只有失败的派单任务可以重试"
            );
        }

        CampusOrder order =
                getOrderOrThrow(task.getOrderId());

        validateOrderCanDispatch(order);

        LambdaUpdateWrapper<DispatchTask> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                DispatchTask::getId,
                task.getId()
        );

        wrapper.eq(
                DispatchTask::getVersion,
                safeVersion(task.getVersion())
        );

        wrapper.eq(
                DispatchTask::getTaskStatus,
                DispatchTaskStatusEnum.FAILED.getCode()
        );

        wrapper.eq(
                DispatchTask::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                DispatchTask::getDispatchType,
                DispatchTypeEnum.RETRY.getCode()
        );

        wrapper.set(
                DispatchTask::getTaskStatus,
                DispatchTaskStatusEnum.PENDING.getCode()
        );

        wrapper.set(
                DispatchTask::getFailReason,
                null
        );

        wrapper.set(
                DispatchTask::getStartedAt,
                null
        );

        wrapper.set(
                DispatchTask::getFinishedAt,
                null
        );

        wrapper.set(
                DispatchTask::getUpdateUser,
                adminId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                dispatchTaskMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_CONCURRENT_CHANGED
            );
        }

        DispatchTask updatedTask =
                dispatchTaskMapper.selectById(
                        task.getId()
                );

        dispatchOutboxEventWriter.saveAutoDispatchEvent(
                updatedTask,
                adminId,
                retryDTO.getRequestId()
        );

        DispatchTaskVO taskVO =
                toTaskVO(updatedTask);

        dispatchCacheService.putTaskProgress(taskVO);

        return toOperationVO(
                order,
                updatedTask,
                "失败派单任务已重新提交"
        );
    }

    private DispatchTask createDispatchTask(
            CampusOrder order,
            String dispatchType,
            String triggerSource,
            Integer taskStatus,
            String requestId,
            Long operatorId) {

        DispatchTask task =
                new DispatchTask();

        task.setSchoolId(actualSchoolId(order));
        task.setCampusId(actualCampusId(order));
        task.setTaskNo(DispatchNoGenerator.taskNo());
        task.setRequestId(requestId);
        task.setOrderId(order.getId());
        task.setOrderNo(order.getOrderNo());
        task.setDispatchType(dispatchType);
        task.setTriggerSource(triggerSource);
        task.setTaskStatus(taskStatus);
        task.setCandidateCount(0);
        task.setVersion(0);
        task.setCreateUser(operatorId == null ? 0L : operatorId);
        task.setUpdateUser(operatorId == null ? 0L : operatorId);
        task.setDeleted(NOT_DELETED);

        if (DispatchTaskStatusEnum.SUCCESS
                .getCode()
                .equals(taskStatus)) {
            task.setStartedAt(LocalDateTime.now());
            task.setFinishedAt(LocalDateTime.now());
        }

        try {
            int rows =
                    dispatchTaskMapper.insert(task);

            if (rows != 1 || task.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.DISPATCH_TASK_EXECUTE_FAILED,
                        "派单任务创建失败"
                );
            }

            return task;

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_DUPLICATED
            );
        }
    }

    private void assignOrderToRunner(
            CampusOrder order,
            RunnerProfile runner,
            Long operatorId,
            String operationDesc) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> orderWrapper =
                new LambdaUpdateWrapper<>();

        orderWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        orderWrapper.eq(
                CampusOrder::getVersion,
                safeVersion(order.getVersion())
        );

        orderWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_ACCEPT.getCode()
        );

        orderWrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        orderWrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        orderWrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
        );

        orderWrapper.isNull(
                CampusOrder::getRunnerId
        );

        orderWrapper.ne(
                CampusOrder::getUserId,
                runner.getUserId()
        );

        orderWrapper.set(
                CampusOrder::getRunnerId,
                runner.getUserId()
        );

        orderWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.ACCEPTED.getCode()
        );

        orderWrapper.set(
                CampusOrder::getAcceptTime,
                now
        );

        orderWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        orderWrapper.set(
                CampusOrder::getUpdateUser,
                operatorId == null ? 0L : operatorId
        );

        orderWrapper.setSql(
                "version = version + 1"
        );

        int orderRows =
                campusOrderMapper.update(
                        null,
                        orderWrapper
                );

        if (orderRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_ALREADY_ASSIGNED,
                    "订单已被接走或状态已发生变化"
            );
        }

        LambdaUpdateWrapper<OrderFundRecord> fundWrapper =
                new LambdaUpdateWrapper<>();

        fundWrapper.eq(
                OrderFundRecord::getOrderId,
                order.getId()
        );

        fundWrapper.eq(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        fundWrapper.eq(
                OrderFundRecord::getDeleted,
                NOT_DELETED
        );

        fundWrapper.isNull(
                OrderFundRecord::getRunnerId
        );

        fundWrapper.set(
                OrderFundRecord::getRunnerId,
                runner.getUserId()
        );

        fundWrapper.set(
                OrderFundRecord::getUpdateTime,
                now
        );

        fundWrapper.set(
                OrderFundRecord::getUpdateUser,
                operatorId == null ? 0L : operatorId
        );

        fundWrapper.setSql(
                "version = version + 1"
        );

        int fundRows =
                orderFundRecordMapper.update(
                        null,
                        fundWrapper
                );

        if (fundRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录不存在或状态异常"
            );
        }

        LambdaUpdateWrapper<RunnerProfile> runnerWrapper =
                new LambdaUpdateWrapper<>();

        runnerWrapper.eq(
                RunnerProfile::getId,
                runner.getId()
        );

        runnerWrapper.eq(
                RunnerProfile::getRunnerStatus,
                RUNNER_STATUS_NORMAL
        );

        runnerWrapper.eq(
                RunnerProfile::getCanAcceptOrder,
                CAN_ACCEPT_ORDER
        );

        runnerWrapper.eq(
                RunnerProfile::getDeleted,
                NOT_DELETED
        );

        runnerWrapper.setSql(
                "total_orders = total_orders + 1"
        );

        runnerWrapper.set(
                RunnerProfile::getUpdateTime,
                now
        );

        runnerWrapper.set(
                RunnerProfile::getUpdateUser,
                operatorId == null ? 0L : operatorId
        );

        int runnerRows =
                runnerProfileMapper.update(
                        null,
                        runnerWrapper
                );

        if (runnerRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "跑腿员状态已变化，分派失败"
            );
        }

        CampusOrder updatedOrder =
                getOrderOrThrow(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_ACCEPT.getCode(),
                OrderStatusEnum.ACCEPTED.getCode(),
                OrderEventTypeEnum.ACCEPT_ORDER.getCode(),
                OrderOperatorTypeEnum.ADMIN.getCode(),
                operatorId == null ? 0L : operatorId,
                operationDesc,
                null
        );
    }

    private void saveStatusLog(
            CampusOrder order,
            Integer fromStatus,
            Integer toStatus,
            Integer eventType,
            Integer operatorType,
            Long operatorId,
            String operationDesc,
            String reason) {

        OrderStatusLog log =
                new OrderStatusLog();

        log.setSchoolId(actualSchoolId(order));
        log.setCampusId(actualCampusId(order));
        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setEventType(eventType);
        log.setOperatorType(operatorType);
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setOperationDesc(operationDesc);
        log.setReason(reason);
        log.setCreateUser(operatorId == null ? 0L : operatorId);
        log.setUpdateUser(operatorId == null ? 0L : operatorId);
        log.setDeleted(NOT_DELETED);

        int rows =
                orderStatusLogMapper.insert(log);

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单状态日志保存失败"
            );
        }
    }

    private List<DispatchTaskCandidateVO> calculateCandidateVOs(
            CampusOrder order,
            DispatchConfig config,
            Integer limit) {

        CampusLocationDict targetLocation =
                getDispatchTargetLocation(order);

        List<RunnerProfile> runners =
                listAvailableRunners(order);

        List<DispatchTaskCandidateVO> candidates =
                runners.stream()
                        .map(runner -> calculateOneCandidate(
                                order,
                                config,
                                targetLocation,
                                runner
                        ))
                        .filter(result ->
                                Boolean.TRUE.equals(
                                        result.getWithinDispatchDistance()
                                )
                        )
                        .sorted(
                                Comparator
                                        .comparing(
                                                DispatchCandidateScoreResult::getTotalScore
                                        )
                                        .reversed()
                                        .thenComparing(result ->
                                                result.getDistanceMeters() == null
                                                        ? BigDecimal.valueOf(Long.MAX_VALUE)
                                                        : result.getDistanceMeters()
                                        )
                        )
                        .limit(limit)
                        .map(result -> toCandidateVO(
                                order,
                                result
                        ))
                        .toList();

        if (candidates.isEmpty()) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_CANDIDATE_EMPTY
            );
        }

        return candidates;
    }

    private DispatchCandidateScoreResult calculateOneCandidate(
            CampusOrder order,
            DispatchConfig config,
            CampusLocationDict targetLocation,
            RunnerProfile runner) {

        RunnerLocationLatest latestLocation =
                runnerLocationLatestMapper
                        .selectLatestByRunnerId(
                                runner.getUserId()
                        );

        CampusLocationDict dormLocation =
                null;

        if (runner.getDormLocationId() != null) {
            dormLocation =
                    campusLocationDictMapper.selectById(
                            runner.getDormLocationId()
                    );
        }

        DispatchCandidateScoreContext context =
                DispatchCandidateScoreContext
                        .builder()
                        .config(config)
                        .order(order)
                        .pickupLocation(targetLocation)
                        .runnerProfile(runner)
                        .runnerLatestLocation(latestLocation)
                        .runnerDormLocation(dormLocation)
                        .build();

        return scoreEngine.calculate(context);
    }

    private void saveSelectedCandidateIfPossible(
            DispatchTask task,
            CampusOrder order,
            RunnerProfile runner,
            Long operatorId) {

        try {
            DispatchConfig config =
                    getDispatchConfigWithCache(
                            actualSchoolId(order),
                            actualCampusId(order)
                    );

            CampusLocationDict target =
                    getDispatchTargetLocation(order);

            DispatchCandidateScoreResult result =
                    calculateOneCandidate(
                            order,
                            config,
                            target,
                            runner
                    );

            DispatchTaskCandidate candidate =
                    new DispatchTaskCandidate();

            candidate.setSchoolId(actualSchoolId(order));
            candidate.setCampusId(actualCampusId(order));
            candidate.setTaskId(task.getId());
            candidate.setTaskNo(task.getTaskNo());
            candidate.setOrderId(order.getId());
            candidate.setOrderNo(order.getOrderNo());
            candidate.setRunnerId(runner.getUserId());
            candidate.setRunnerName(runner.getRealName());
            candidate.setRunnerPhone(runner.getPhone());
            candidate.setDistanceMeters(result.getDistanceMeters());
            candidate.setDistanceScore(result.getDistanceScore());
            candidate.setRatingScore(result.getRatingScore());
            candidate.setCreditScore(result.getCreditScore());
            candidate.setActivityScore(result.getActivityScore());
            candidate.setTotalScore(result.getTotalScore());
            candidate.setScoreDetailJson(result.getScoreDetailJson());
            candidate.setCandidateStatus(
                    DispatchCandidateStatusEnum
                            .SELECTED
                            .getCode()
            );
            candidate.setVersion(0);
            candidate.setCreateUser(operatorId == null ? 0L : operatorId);
            candidate.setUpdateUser(operatorId == null ? 0L : operatorId);
            candidate.setDeleted(NOT_DELETED);

            dispatchTaskCandidateMapper.insert(candidate);

            LambdaUpdateWrapper<DispatchTask> wrapper =
                    new LambdaUpdateWrapper<>();

            wrapper.eq(
                    DispatchTask::getId,
                    task.getId()
            );

            wrapper.eq(
                    DispatchTask::getDeleted,
                    NOT_DELETED
            );

            wrapper.set(
                    DispatchTask::getSelectedScore,
                    result.getTotalScore()
            );

            dispatchTaskMapper.update(
                    null,
                    wrapper
            );

        } catch (Exception ignored) {
            /*
             * 人工派单主流程已经成功时，
             * 候选评分保存失败不影响订单分派。
             */
        }
    }

    private List<RunnerProfile> listAvailableRunners(
            CampusOrder order) {

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getSchoolId,
                actualSchoolId(order)
        );

        wrapper.eq(
                RunnerProfile::getCampusId,
                actualCampusId(order)
        );

        wrapper.eq(
                RunnerProfile::getRunnerStatus,
                RUNNER_STATUS_NORMAL
        );

        wrapper.eq(
                RunnerProfile::getCanAcceptOrder,
                CAN_ACCEPT_ORDER
        );

        wrapper.eq(
                RunnerProfile::getDeleted,
                NOT_DELETED
        );

        wrapper.ne(
                RunnerProfile::getUserId,
                order.getUserId()
        );

        wrapper.orderByDesc(
                RunnerProfile::getRating
        );

        wrapper.orderByDesc(
                RunnerProfile::getCompletedOrders
        );

        wrapper.last("LIMIT 200");

        return runnerProfileMapper
                .selectList(wrapper)
                .stream()
                .filter(runner -> !isRunnerBusy(
                        runner.getUserId()
                ))
                .toList();
    }

    private boolean isRunnerBusy(
            Long runnerId) {

        if (runnerId == null) {
            return true;
        }

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );

        wrapper.in(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.ACCEPTED.getCode(),
                OrderStatusEnum.PICKED_UP.getCode(),
                OrderStatusEnum.DELIVERING.getCode(),
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );

        wrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
        );

        return campusOrderMapper.selectCount(wrapper) > 0;
    }

    private CampusLocationDict getDispatchTargetLocation(
            CampusOrder order) {

        Long locationId =
                order.getPickupLocationId() != null
                        ? order.getPickupLocationId()
                        : order.getDeliveryLocationId();

        if (locationId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单缺少派单目标地点"
            );
        }

        CampusLocationDict location =
                campusLocationDictMapper.selectById(
                        locationId
                );

        if (location == null
                || isDeleted(location.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单目标地点不存在"
            );
        }

        if (location.getLongitude() == null
                || location.getLatitude() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ETA_LOCATION_COORDINATE_MISSING,
                    "派单目标地点未配置经纬度"
            );
        }

        return location;
    }

    private RunnerProfile getAvailableRunnerOrThrow(
            Long runnerId,
            CampusOrder order) {

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                runnerId
        );

        wrapper.eq(
                RunnerProfile::getDeleted,
                NOT_DELETED
        );

        wrapper.last("LIMIT 1");

        RunnerProfile runner =
                runnerProfileMapper.selectOne(wrapper);

        if (runner == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_NOT_FOUND
            );
        }

        if (!RUNNER_STATUS_NORMAL.equals(
                runner.getRunnerStatus())
                || !CAN_ACCEPT_ORDER.equals(
                runner.getCanAcceptOrder())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED
            );
        }

        if (!actualSchoolId(order).equals(
                runner.getSchoolId())
                || !actualCampusId(order).equals(
                runner.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "跑腿员不属于当前订单校区"
            );
        }

        if (order.getUserId().equals(
                runner.getUserId())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_CANNOT_ACCEPT_SELF_ORDER
            );
        }

        return runner;
    }

    private void validateOrderCanDispatch(
            CampusOrder order) {

        if (order == null
                || order.getId() == null
                || isDeleted(order.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_NOT_FOUND
            );
        }

        if (order.getRunnerId() != null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_ALREADY_ASSIGNED
            );
        }

        if (!OrderStatusEnum.WAIT_ACCEPT
                .getCode()
                .equals(order.getOrderStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_STATUS_NOT_ALLOWED
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_NOT_PAID
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_FUND_STATUS_INVALID
            );
        }
    }

    private CampusOrder getOrderOrThrow(
            Long orderId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(orderId);

        if (order == null || isDeleted(order.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_NOT_FOUND
            );
        }

        return order;
    }

    private DispatchTask getTaskOrThrow(
            Long taskId) {

        if (taskId == null || taskId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单任务ID不合法"
            );
        }

        DispatchTask task =
                dispatchTaskMapper.selectById(taskId);

        if (task == null || isDeleted(task.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_NOT_FOUND
            );
        }

        return task;
    }

    private DispatchConfig getDispatchConfigWithCache(
            Long schoolId,
            Long campusId) {

        DispatchConfig cached =
                dispatchCacheService.getConfig(
                        schoolId,
                        campusId
                );

        if (cached != null) {
            return cached;
        }

        DispatchConfig config =
                getDispatchConfigFromDbOrThrow(
                        schoolId,
                        campusId
                );

        dispatchCacheService.putConfig(config);

        return config;
    }

    private DispatchConfig getDispatchConfigFromDbOrThrow(
            Long schoolId,
            Long campusId) {

        DispatchConfig config =
                dispatchConfigMapper.selectByCampus(
                        schoolId,
                        campusId
                );

        if (config == null
                || isDeleted(config.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_NOT_FOUND
            );
        }

        return config;
    }

    private void normalizeConfigUpdateDTO(
            DispatchConfigUpdateDTO dto) {

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单配置请求不能为空"
            );
        }

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setModelMode(trimToNull(dto.getModelMode()));
        dto.setActiveModelVersion(
                trimToNull(dto.getActiveModelVersion())
        );

        dto.setDistanceWeight(scale4(dto.getDistanceWeight()));
        dto.setRatingWeight(scale4(dto.getRatingWeight()));
        dto.setCreditWeight(scale4(dto.getCreditWeight()));
        dto.setActivityWeight(scale4(dto.getActivityWeight()));
    }

    private void validateConfigUpdateDTO(
            DispatchConfigUpdateDTO dto) {

        validateRequestId(dto.getRequestId());

        if (!DispatchEnabledStatusEnum.isValid(dto.getEnabled())
                || !DispatchEnabledStatusEnum.isValid(dto.getAutoDispatchEnabled())
                || !DispatchEnabledStatusEnum.isValid(dto.getRecommendEnabled())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_INVALID,
                    "启用状态不合法"
            );
        }

        if (!DispatchModelModeEnum.isValid(dto.getModelMode())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_INVALID,
                    "派单模型模式不合法"
            );
        }

        if (!StringUtils.hasText(dto.getActiveModelVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_INVALID,
                    "模型版本不能为空"
            );
        }

        BigDecimal sum =
                dto.getDistanceWeight()
                        .add(dto.getRatingWeight())
                        .add(dto.getCreditWeight())
                        .add(dto.getActivityWeight());

        if (sum.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_INVALID,
                    "派单权重之和必须大于0"
            );
        }

        if (dto.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CONFIG_CONCURRENT_CHANGED,
                    "缺少配置版本号"
            );
        }
    }

    private void normalizeAutoStartDTO(
            DispatchAutoStartDTO dto) {

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "自动派单请求不能为空"
            );
        }

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setRemark(trimToNull(dto.getRemark()));
    }

    private void normalizeManualAssignDTO(
            DispatchManualAssignDTO dto) {

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "人工派单请求不能为空"
            );
        }

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setAssignReason(trimToNull(dto.getAssignReason()));
    }

    private void normalizeRetryDTO(
            DispatchTaskRetryDTO dto) {

        if (dto == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "重试派单请求不能为空"
            );
        }

        dto.setRequestId(trimToNull(dto.getRequestId()));
        dto.setRetryReason(trimToNull(dto.getRetryReason()));
    }

    private void normalizeCandidateQuery(
            DispatchCandidateQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "候选人查询参数不能为空"
            );
        }

        if (queryDTO.getLimit() == null
                || queryDTO.getLimit() <= 0) {
            queryDTO.setLimit(10);
        }

        if (queryDTO.getLimit() > 100) {
            queryDTO.setLimit(100);
        }
    }

    private void normalizeTaskPageQuery(
            DispatchTaskPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单任务查询参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() <= 0) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() <= 0) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }

        queryDTO.setTaskNo(trimToNull(queryDTO.getTaskNo()));
        queryDTO.setOrderNo(trimToNull(queryDTO.getOrderNo()));
        queryDTO.setDispatchType(trimToNull(queryDTO.getDispatchType()));

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private DispatchConfigVO toConfigVO(
            DispatchConfig config) {

        DispatchConfigVO vo =
                new DispatchConfigVO();

        vo.setId(config.getId());
        vo.setSchoolId(config.getSchoolId());
        vo.setCampusId(config.getCampusId());

        vo.setEnabled(config.getEnabled());
        vo.setEnabledName(
                DispatchEnabledStatusEnum.getDescByCode(
                        config.getEnabled()
                )
        );

        vo.setAutoDispatchEnabled(
                config.getAutoDispatchEnabled()
        );

        vo.setAutoDispatchEnabledName(
                DispatchEnabledStatusEnum.getDescByCode(
                        config.getAutoDispatchEnabled()
                )
        );

        vo.setRecommendEnabled(
                config.getRecommendEnabled()
        );

        vo.setRecommendEnabledName(
                DispatchEnabledStatusEnum.getDescByCode(
                        config.getRecommendEnabled()
                )
        );

        vo.setMaxCandidateCount(config.getMaxCandidateCount());
        vo.setMaxDispatchDistanceMeters(config.getMaxDispatchDistanceMeters());
        vo.setDispatchTimeoutSeconds(config.getDispatchTimeoutSeconds());
        vo.setRecommendCacheSeconds(config.getRecommendCacheSeconds());

        vo.setDistanceWeight(config.getDistanceWeight());
        vo.setRatingWeight(config.getRatingWeight());
        vo.setCreditWeight(config.getCreditWeight());
        vo.setActivityWeight(config.getActivityWeight());

        vo.setModelMode(config.getModelMode());
        vo.setModelModeName(
                DispatchModelModeEnum.getDescByCode(
                        config.getModelMode()
                )
        );

        vo.setActiveModelVersion(config.getActiveModelVersion());
        vo.setVersion(config.getVersion());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());

        return vo;
    }

    private DispatchTaskVO toTaskVO(
            DispatchTask task) {

        DispatchTaskVO vo =
                new DispatchTaskVO();

        vo.setId(task.getId());
        vo.setTaskNo(task.getTaskNo());
        vo.setRequestId(task.getRequestId());
        vo.setSchoolId(task.getSchoolId());
        vo.setCampusId(task.getCampusId());
        vo.setOrderId(task.getOrderId());
        vo.setOrderNo(task.getOrderNo());

        vo.setDispatchType(task.getDispatchType());
        vo.setDispatchTypeName(
                DispatchTypeEnum.getDescByCode(
                        task.getDispatchType()
                )
        );

        vo.setTriggerSource(task.getTriggerSource());
        vo.setTriggerSourceName(
                DispatchTriggerSourceEnum.getDescByCode(
                        task.getTriggerSource()
                )
        );

        vo.setTaskStatus(task.getTaskStatus());
        vo.setTaskStatusName(
                DispatchTaskStatusEnum.getDescByCode(
                        task.getTaskStatus()
                )
        );

        vo.setSelectedRunnerId(task.getSelectedRunnerId());
        vo.setSelectedRunnerName(task.getSelectedRunnerName());
        vo.setSelectedScore(task.getSelectedScore());
        vo.setCandidateCount(task.getCandidateCount());
        vo.setFailReason(task.getFailReason());
        vo.setStartedAt(task.getStartedAt());
        vo.setFinishedAt(task.getFinishedAt());
        vo.setVersion(task.getVersion());
        vo.setCreateTime(task.getCreateTime());
        vo.setUpdateTime(task.getUpdateTime());

        return vo;
    }

    private DispatchTaskCandidateVO toCandidateVO(
            DispatchTaskCandidate candidate) {

        DispatchTaskCandidateVO vo =
                new DispatchTaskCandidateVO();

        vo.setId(candidate.getId());
        vo.setTaskId(candidate.getTaskId());
        vo.setTaskNo(candidate.getTaskNo());
        vo.setOrderId(candidate.getOrderId());
        vo.setOrderNo(candidate.getOrderNo());
        vo.setRunnerId(candidate.getRunnerId());
        vo.setRunnerName(candidate.getRunnerName());
        vo.setRunnerPhone(candidate.getRunnerPhone());
        vo.setDistanceMeters(candidate.getDistanceMeters());
        vo.setDistanceScore(candidate.getDistanceScore());
        vo.setRatingScore(candidate.getRatingScore());
        vo.setCreditScore(candidate.getCreditScore());
        vo.setActivityScore(candidate.getActivityScore());
        vo.setTotalScore(candidate.getTotalScore());
        vo.setScoreDetailJson(candidate.getScoreDetailJson());
        vo.setCandidateStatus(candidate.getCandidateStatus());
        vo.setCandidateStatusName(
                DispatchCandidateStatusEnum.getDescByCode(
                        candidate.getCandidateStatus()
                )
        );
        vo.setCreateTime(candidate.getCreateTime());

        return vo;
    }

    private DispatchTaskCandidateVO toCandidateVO(
            CampusOrder order,
            DispatchCandidateScoreResult result) {

        DispatchTaskCandidateVO vo =
                new DispatchTaskCandidateVO();

        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setRunnerId(result.getRunnerId());
        vo.setRunnerName(result.getRunnerName());
        vo.setRunnerPhone(result.getRunnerPhone());
        vo.setDistanceMeters(result.getDistanceMeters());
        vo.setDistanceScore(result.getDistanceScore());
        vo.setRatingScore(result.getRatingScore());
        vo.setCreditScore(result.getCreditScore());
        vo.setActivityScore(result.getActivityScore());
        vo.setTotalScore(result.getTotalScore());
        vo.setScoreDetailJson(result.getScoreDetailJson());
        vo.setCandidateStatus(
                DispatchCandidateStatusEnum
                        .CANDIDATE
                        .getCode()
        );
        vo.setCandidateStatusName(
                DispatchCandidateStatusEnum
                        .CANDIDATE
                        .getDesc()
        );

        return vo;
    }

    private DispatchOperationVO toOperationVO(
            CampusOrder order,
            DispatchTask task,
            String operationDesc) {

        DispatchOperationVO vo =
                new DispatchOperationVO();

        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setTaskId(task.getId());
        vo.setTaskNo(task.getTaskNo());
        vo.setDispatchType(task.getDispatchType());
        vo.setTaskStatus(task.getTaskStatus());
        vo.setTaskStatusName(
                DispatchTaskStatusEnum.getDescByCode(
                        task.getTaskStatus()
                )
        );
        vo.setSelectedRunnerId(task.getSelectedRunnerId());
        vo.setSelectedRunnerName(task.getSelectedRunnerName());
        vo.setOperationDesc(operationDesc);
        vo.setOperationTime(LocalDateTime.now());

        return vo;
    }

    private Map<String, Object> buildConfigUpdateHashParams(
            Long adminId,
            Long configId,
            DispatchConfigUpdateDTO dto) {

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operation", "DISPATCH_CONFIG_UPDATE");
        params.put("adminId", adminId);
        params.put("configId", configId);
        params.put("requestId", dto.getRequestId());
        params.put("enabled", dto.getEnabled());
        params.put("autoDispatchEnabled", dto.getAutoDispatchEnabled());
        params.put("recommendEnabled", dto.getRecommendEnabled());
        params.put("maxCandidateCount", dto.getMaxCandidateCount());
        params.put("maxDispatchDistanceMeters", dto.getMaxDispatchDistanceMeters());
        params.put("dispatchTimeoutSeconds", dto.getDispatchTimeoutSeconds());
        params.put("recommendCacheSeconds", dto.getRecommendCacheSeconds());
        params.put("distanceWeight", dto.getDistanceWeight());
        params.put("ratingWeight", dto.getRatingWeight());
        params.put("creditWeight", dto.getCreditWeight());
        params.put("activityWeight", dto.getActivityWeight());
        params.put("modelMode", dto.getModelMode());
        params.put("activeModelVersion", dto.getActiveModelVersion());
        params.put("version", dto.getVersion());

        return params;
    }

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(StandardCharsets.UTF_8)
                    );

            return HexFormat.of()
                    .formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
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

    private Long getCurrentAdminId() {

        Object loginId;

        try {
            loginId =
                    StpKit.ADMIN.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        try {
            return Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录ID不合法"
            );
        }
    }

    private Long actualSchoolId(
            CampusOrder order) {

        return order.getSchoolId() == null
                ? defaultSchoolId
                : order.getSchoolId();
    }

    private Long actualCampusId(
            CampusOrder order) {

        return order.getCampusId() == null
                ? defaultCampusId
                : order.getCampusId();
    }

    private Integer safeVersion(
            Integer version) {

        return version == null ? 0 : version;
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(
            String value) {

        return value == null ? "" : value;
    }

    private BigDecimal scale4(
            BigDecimal value) {

        if (value == null) {
            return null;
        }

        return value.setScale(
                4,
                RoundingMode.HALF_UP
        );
    }
}