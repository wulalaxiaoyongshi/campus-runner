package com.campus.runner.modules.dispatch.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreContext;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreEngine;
import com.campus.runner.modules.dispatch.engine.DispatchCandidateScoreResult;
import com.campus.runner.modules.dispatch.entity.DispatchConfig;
import com.campus.runner.modules.dispatch.entity.DispatchTask;
import com.campus.runner.modules.dispatch.entity.DispatchTaskCandidate;
import com.campus.runner.modules.dispatch.enums.DispatchCandidateStatusEnum;
import com.campus.runner.modules.dispatch.enums.DispatchEnabledStatusEnum;
import com.campus.runner.modules.dispatch.enums.DispatchTaskStatusEnum;
import com.campus.runner.modules.dispatch.mapper.DispatchConfigMapper;
import com.campus.runner.modules.dispatch.mapper.DispatchTaskCandidateMapper;
import com.campus.runner.modules.dispatch.mapper.DispatchTaskMapper;
import com.campus.runner.modules.dispatch.mq.message.DispatchAutoStartMessage;
import com.campus.runner.modules.dispatch.service.DispatchAsyncTaskService;
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能派单异步任务实现。
 *
 * 由 RocketMQ Consumer 调用。
 *
 * 企业级设计：
 * 1. 自动派单在独立事务中执行。
 * 2. 执行失败时，不让订单产生半更新。
 * 3. 失败原因写回 dispatch_task，后台可以查看并重试。
 * 4. 派单成功后，订单、资金、跑腿员统计、状态日志、ETA 事件同事务提交。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchAsyncTaskServiceImpl
        implements DispatchAsyncTaskService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer RUNNER_STATUS_NORMAL = 1;

    private static final Integer CAN_ACCEPT_ORDER = 1;

    private static final int MAX_FAIL_REASON_LENGTH = 1000;

    private final DispatchTaskMapper dispatchTaskMapper;

    private final DispatchTaskCandidateMapper dispatchTaskCandidateMapper;

    private final DispatchConfigMapper dispatchConfigMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final RunnerProfileMapper runnerProfileMapper;

    private final RunnerLocationLatestMapper runnerLocationLatestMapper;

    private final CampusLocationDictMapper campusLocationDictMapper;

    private final OrderFundRecordMapper orderFundRecordMapper;

    private final OrderStatusLogMapper orderStatusLogMapper;

    private final DispatchCandidateScoreEngine scoreEngine;

    private final EtaRecalculateEventService etaRecalculateEventService;

    private final TransactionTemplate transactionTemplate;

    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;

    @Override
    public void executeAutoDispatch(
            DispatchAutoStartMessage message) {

        validateMessage(message);

        try {
            transactionTemplate.executeWithoutResult(status ->
                    doExecuteAutoDispatch(message)
            );

        } catch (Exception exception) {
            log.error(
                    "自动派单任务执行失败，taskId={}, taskNo={}, orderId={}",
                    message.getTaskId(),
                    message.getTaskNo(),
                    message.getOrderId(),
                    exception
            );

            markTaskFailedSafely(
                    message.getTaskId(),
                    exception.getMessage()
            );
        }
    }

    private void doExecuteAutoDispatch(
            DispatchAutoStartMessage message) {

        DispatchTask task =
                getPendingTaskForUpdate(
                        message.getTaskId()
                );

        if (task == null) {
            return;
        }

        markTaskRunning(task);

        DispatchTask runningTask =
                dispatchTaskMapper.selectByIdForUpdate(
                        task.getId()
                );

        CampusOrder order =
                getOrderOrThrow(
                        runningTask.getOrderId()
                );

        validateOrderCanDispatch(order);

        DispatchConfig config =
                getEnabledDispatchConfig(
                        order.getSchoolId(),
                        order.getCampusId()
                );

        List<CandidateHolder> holders =
                calculateAndSaveCandidates(
                        runningTask,
                        order,
                        config
                );

        if (holders.isEmpty()) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_CANDIDATE_EMPTY
            );
        }

        CandidateHolder selected =
                holders.get(0);

        /*
         * 派单前再次检查跑腿员是否已有进行中的订单。
         */
        if (isRunnerBusy(selected.runner().getUserId())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "最高分跑腿员当前已有进行中的订单，请重试派单"
            );
        }

        assignOrderToRunner(
                order,
                selected.runner(),
                message.getOperatorId()
        );

        markCandidateSelected(
                runningTask,
                selected.candidate()
        );

        CampusOrder updatedOrder =
                getOrderOrThrow(order.getId());

        markTaskSuccess(
                runningTask,
                selected.runner(),
                selected.score().getTotalScore(),
                holders.size(),
                message.getOperatorId()
        );

        /*
         * 派单成功后触发 ETA 重算。
         */
        etaRecalculateEventService.publishOrderAcceptedEvent(
                updatedOrder,
                message.getOperatorId()
        );

        /*
         * 自动派单成功后，联动推荐生命周期。
         */
        dispatchRecommendationLifecycleService.afterOrderAssigned(
                updatedOrder.getId(),
                selected.runner().getUserId()
        );
    }

    /**
     * 只处理待执行任务。
     *
     * 如果 MQ 重复投递，而任务已经成功，则直接跳过。
     */
    private DispatchTask getPendingTaskForUpdate(
            Long taskId) {

        DispatchTask task =
                dispatchTaskMapper.selectByIdForUpdate(
                        taskId
                );

        if (task == null || isDeleted(task.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_NOT_FOUND
            );
        }

        if (DispatchTaskStatusEnum.SUCCESS
                .getCode()
                .equals(task.getTaskStatus())) {

            log.info(
                    "自动派单任务已成功，跳过重复消息，taskId={}",
                    taskId
            );
            return null;
        }

        if (DispatchTaskStatusEnum.RUNNING
                .getCode()
                .equals(task.getTaskStatus())) {

            log.info(
                    "自动派单任务正在执行，跳过重复消息，taskId={}",
                    taskId
            );
            return null;
        }

        if (!DispatchTaskStatusEnum.PENDING
                .getCode()
                .equals(task.getTaskStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_TASK_STATUS_NOT_ALLOWED,
                    "派单任务不是待执行状态"
            );
        }

        return task;
    }

    private void markTaskRunning(
            DispatchTask task) {

        LocalDateTime now =
                LocalDateTime.now();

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
                DispatchTaskStatusEnum.PENDING.getCode()
        );

        wrapper.eq(
                DispatchTask::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                DispatchTask::getTaskStatus,
                DispatchTaskStatusEnum.RUNNING.getCode()
        );

        wrapper.set(
                DispatchTask::getStartedAt,
                now
        );

        wrapper.set(
                DispatchTask::getFailReason,
                null
        );

        wrapper.set(
                DispatchTask::getUpdateTime,
                now
        );

        wrapper.set(
                DispatchTask::getUpdateUser,
                0L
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
                    ErrorCodeEnum.DISPATCH_TASK_CONCURRENT_CHANGED,
                    "派单任务状态已变化"
            );
        }
    }

    private List<CandidateHolder> calculateAndSaveCandidates(
            DispatchTask task,
            CampusOrder order,
            DispatchConfig config) {

        CampusLocationDict targetLocation =
                getDispatchTargetLocation(order);

        List<RunnerProfile> runners =
                listAvailableRunners(order);

        List<CandidateHolder> holders =
                new ArrayList<>();

        for (RunnerProfile runner : runners) {
            DispatchCandidateScoreResult score =
                    calculateOneCandidate(
                            order,
                            config,
                            targetLocation,
                            runner
                    );

            if (!Boolean.TRUE.equals(
                    score.getWithinDispatchDistance())) {
                continue;
            }

            DispatchTaskCandidate candidate =
                    saveCandidate(
                            task,
                            order,
                            runner,
                            score
                    );

            holders.add(
                    new CandidateHolder(
                            runner,
                            candidate,
                            score
                    )
            );
        }

        holders.sort((left, right) ->
                right.score()
                        .getTotalScore()
                        .compareTo(
                                left.score()
                                        .getTotalScore()
                        )
        );

        return holders;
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

    private DispatchTaskCandidate saveCandidate(
            DispatchTask task,
            CampusOrder order,
            RunnerProfile runner,
            DispatchCandidateScoreResult score) {

        DispatchTaskCandidate candidate =
                new DispatchTaskCandidate();

        candidate.setSchoolId(order.getSchoolId());
        candidate.setCampusId(order.getCampusId());
        candidate.setTaskId(task.getId());
        candidate.setTaskNo(task.getTaskNo());
        candidate.setOrderId(order.getId());
        candidate.setOrderNo(order.getOrderNo());
        candidate.setRunnerId(runner.getUserId());
        candidate.setRunnerName(runner.getRealName());
        candidate.setRunnerPhone(runner.getPhone());
        candidate.setDistanceMeters(score.getDistanceMeters());
        candidate.setDistanceScore(score.getDistanceScore());
        candidate.setRatingScore(score.getRatingScore());
        candidate.setCreditScore(score.getCreditScore());
        candidate.setActivityScore(score.getActivityScore());
        candidate.setTotalScore(score.getTotalScore());
        candidate.setScoreDetailJson(score.getScoreDetailJson());
        candidate.setCandidateStatus(
                DispatchCandidateStatusEnum.CANDIDATE.getCode()
        );
        candidate.setVersion(0);
        candidate.setCreateUser(0L);
        candidate.setUpdateUser(0L);
        candidate.setDeleted(NOT_DELETED);

        int rows =
                dispatchTaskCandidateMapper.insert(candidate);

        if (rows != 1 || candidate.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_CANDIDATE_CALC_FAILED,
                    "派单候选人保存失败"
            );
        }

        return candidate;
    }

    private void markCandidateSelected(
            DispatchTask task,
            DispatchTaskCandidate selectedCandidate) {

        LambdaUpdateWrapper<DispatchTaskCandidate> selectedWrapper =
                new LambdaUpdateWrapper<>();

        selectedWrapper.eq(
                DispatchTaskCandidate::getId,
                selectedCandidate.getId()
        );

        selectedWrapper.eq(
                DispatchTaskCandidate::getDeleted,
                NOT_DELETED
        );

        selectedWrapper.set(
                DispatchTaskCandidate::getCandidateStatus,
                DispatchCandidateStatusEnum.SELECTED.getCode()
        );

        selectedWrapper.setSql(
                "version = version + 1"
        );

        dispatchTaskCandidateMapper.update(
                null,
                selectedWrapper
        );

        LambdaUpdateWrapper<DispatchTaskCandidate> skippedWrapper =
                new LambdaUpdateWrapper<>();

        skippedWrapper.eq(
                DispatchTaskCandidate::getTaskId,
                task.getId()
        );

        skippedWrapper.ne(
                DispatchTaskCandidate::getId,
                selectedCandidate.getId()
        );

        skippedWrapper.eq(
                DispatchTaskCandidate::getDeleted,
                NOT_DELETED
        );

        skippedWrapper.set(
                DispatchTaskCandidate::getCandidateStatus,
                DispatchCandidateStatusEnum.SKIPPED.getCode()
        );

        skippedWrapper.setSql(
                "version = version + 1"
        );

        dispatchTaskCandidateMapper.update(
                null,
                skippedWrapper
        );
    }

    private void assignOrderToRunner(
            CampusOrder order,
            RunnerProfile runner,
            Long operatorId) {

        LocalDateTime now =
                LocalDateTime.now();

        Long updateUser =
                operatorId == null ? 0L : operatorId;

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

        orderWrapper.isNull(
                CampusOrder::getRunnerId
        );

        orderWrapper.ne(
                CampusOrder::getUserId,
                runner.getUserId()
        );

        orderWrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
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
                updateUser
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
                    "订单已被接走或订单状态已变化"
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

        fundWrapper.isNull(
                OrderFundRecord::getRunnerId
        );

        fundWrapper.eq(
                OrderFundRecord::getDeleted,
                NOT_DELETED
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
                updateUser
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
                updateUser
        );

        int runnerRows =
                runnerProfileMapper.update(
                        null,
                        runnerWrapper
                );

        if (runnerRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_RUNNER_STATUS_NOT_ALLOWED,
                    "跑腿员状态已变化"
            );
        }

        CampusOrder updatedOrder =
                getOrderOrThrow(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_ACCEPT.getCode(),
                OrderStatusEnum.ACCEPTED.getCode(),
                updateUser
        );
    }

    private void saveStatusLog(
            CampusOrder order,
            Integer fromStatus,
            Integer toStatus,
            Long operatorId) {

        OrderStatusLog log =
                new OrderStatusLog();

        log.setSchoolId(order.getSchoolId());
        log.setCampusId(order.getCampusId());
        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setEventType(
                OrderEventTypeEnum.ACCEPT_ORDER.getCode()
        );
        log.setOperatorType(
                OrderOperatorTypeEnum.SYSTEM.getCode()
        );
        log.setOperatorId(operatorId == null ? 0L : operatorId);
        log.setOperationDesc("系统智能派单成功");
        log.setReason(null);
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

    private void markTaskSuccess(
            DispatchTask task,
            RunnerProfile selectedRunner,
            BigDecimal selectedScore,
            Integer candidateCount,
            Long operatorId) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<DispatchTask> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                DispatchTask::getId,
                task.getId()
        );

        wrapper.eq(
                DispatchTask::getTaskStatus,
                DispatchTaskStatusEnum.RUNNING.getCode()
        );

        wrapper.eq(
                DispatchTask::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                DispatchTask::getTaskStatus,
                DispatchTaskStatusEnum.SUCCESS.getCode()
        );

        wrapper.set(
                DispatchTask::getSelectedRunnerId,
                selectedRunner.getUserId()
        );

        wrapper.set(
                DispatchTask::getSelectedRunnerName,
                selectedRunner.getRealName()
        );

        wrapper.set(
                DispatchTask::getSelectedScore,
                selectedScore
        );

        wrapper.set(
                DispatchTask::getCandidateCount,
                candidateCount
        );

        wrapper.set(
                DispatchTask::getFinishedAt,
                now
        );

        wrapper.set(
                DispatchTask::getFailReason,
                null
        );

        wrapper.set(
                DispatchTask::getUpdateTime,
                now
        );

        wrapper.set(
                DispatchTask::getUpdateUser,
                operatorId == null ? 0L : operatorId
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
                    ErrorCodeEnum.DISPATCH_TASK_CONCURRENT_CHANGED,
                    "派单任务成功状态更新失败"
            );
        }
    }

    private void markTaskFailedSafely(
            Long taskId,
            String failReason) {

        if (taskId == null) {
            return;
        }

        try {
            transactionTemplate.executeWithoutResult(status -> {
                DispatchTask task =
                        dispatchTaskMapper.selectByIdForUpdate(
                                taskId
                        );

                if (task == null || isDeleted(task.getDeleted())) {
                    return;
                }

                if (DispatchTaskStatusEnum.SUCCESS
                        .getCode()
                        .equals(task.getTaskStatus())) {
                    return;
                }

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
                        DispatchTask::getTaskStatus,
                        DispatchTaskStatusEnum.FAILED.getCode()
                );

                wrapper.set(
                        DispatchTask::getFailReason,
                        truncate(
                                failReason,
                                MAX_FAIL_REASON_LENGTH
                        )
                );

                wrapper.set(
                        DispatchTask::getFinishedAt,
                        LocalDateTime.now()
                );

                wrapper.set(
                        DispatchTask::getUpdateTime,
                        LocalDateTime.now()
                );

                wrapper.set(
                        DispatchTask::getUpdateUser,
                        0L
                );

                wrapper.setSql(
                        "version = version + 1"
                );

                dispatchTaskMapper.update(
                        null,
                        wrapper
                );
            });

        } catch (Exception exception) {
            log.error(
                    "自动派单失败状态回写失败，taskId={}",
                    taskId,
                    exception
            );
        }
    }

    private List<RunnerProfile> listAvailableRunners(
            CampusOrder order) {

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getSchoolId,
                order.getSchoolId()
        );

        wrapper.eq(
                RunnerProfile::getCampusId,
                order.getCampusId()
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

        List<RunnerProfile> runners =
                runnerProfileMapper.selectList(wrapper);

        return runners.stream()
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

    private DispatchConfig getEnabledDispatchConfig(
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

        return config;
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
                campusOrderMapper.selectById(
                        orderId
                );

        if (order == null
                || isDeleted(order.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.DISPATCH_ORDER_NOT_FOUND
            );
        }

        return order;
    }

    private void validateOrderCanDispatch(
            CampusOrder order) {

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

    private void validateMessage(
            DispatchAutoStartMessage message) {

        if (message == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "自动派单消息不能为空"
            );
        }

        if (message.getTaskId() == null
                || message.getTaskId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "自动派单任务ID不能为空"
            );
        }

        if (message.getOrderId() == null
                || message.getOrderId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "自动派单订单ID不能为空"
            );
        }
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

    private String truncate(
            String value,
            int maxLength) {

        if (value == null) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength);
    }

    /**
     * 候选人评分临时对象。
     *
     * 不用 record，避免 Java 版本或 IDE 推断问题。
     */
    private static class CandidateHolder {

        private final RunnerProfile runner;

        private final DispatchTaskCandidate candidate;

        private final DispatchCandidateScoreResult score;

        private CandidateHolder(
                RunnerProfile runner,
                DispatchTaskCandidate candidate,
                DispatchCandidateScoreResult score) {
            this.runner = runner;
            this.candidate = candidate;
            this.score = score;
        }

        public RunnerProfile runner() {
            return runner;
        }

        public DispatchTaskCandidate candidate() {
            return candidate;
        }

        public DispatchCandidateScoreResult score() {
            return score;
        }
    }
}