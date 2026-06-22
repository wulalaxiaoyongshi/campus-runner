package com.campus.runner.modules.timeout.service.impl;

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
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import com.campus.runner.modules.timeout.dto.OrderTimeoutRuleUpdateRequest;
import com.campus.runner.modules.timeout.dto.OrderTimeoutTaskPageQueryDTO;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.dto.TimeoutCompensationScanRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskCancelRequest;
import com.campus.runner.modules.timeout.dto.TimeoutTaskRetryRequest;
import com.campus.runner.modules.timeout.entity.OrderTimeoutRule;
import com.campus.runner.modules.timeout.entity.OrderTimeoutTask;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.enums.OrderTimeoutActionEnum;
import com.campus.runner.modules.timeout.enums.OrderTimeoutRuleStatusEnum;
import com.campus.runner.modules.timeout.enums.OrderTimeoutTaskStatusEnum;
import com.campus.runner.modules.timeout.enums.OutboxAggregateTypeConstant;
import com.campus.runner.modules.timeout.enums.OutboxEventStatusEnum;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutRuleMapper;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.campus.runner.modules.timeout.mq.OrderTimeoutMessage;
import com.campus.runner.modules.timeout.service.AdminOrderTimeoutService;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.campus.runner.modules.timeout.vo.OrderTimeoutOperationResultVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutRuleVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskDetailVO;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskPageVO;
import com.campus.runner.modules.timeout.vo.OutboxEventVO;
import com.campus.runner.modules.timeout.vo.TimeoutCompensationScanResultVO;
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
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 后台订单超时管理服务实现。
 *
 * 企业级关键点：
 * 1. 后台修改、重试、取消、补偿扫描全部做幂等。
 * 2. 任务重试不是直接调用消费者，而是重新写 Outbox，由 Outbox 发布 RocketMQ 消息。
 * 3. 取消任务只改数据库状态；如果 MQ 已经投递，消费者看到任务已取消会跳过。
 * 4. 补偿扫描只重新发布到期未完成任务，不直接关闭订单。
 */
@Service
@RequiredArgsConstructor
public class AdminOrderTimeoutServiceImpl
        implements AdminOrderTimeoutService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final int DEFAULT_SCAN_LIMIT = 100;

    private static final int MAX_SCAN_LIMIT = 500;

    private static final String RULE_UPDATE_KEY_PREFIX =
            "ADMIN:ORDER_TIMEOUT:RULE_UPDATE:";

    private static final String TASK_RETRY_KEY_PREFIX =
            "ADMIN:ORDER_TIMEOUT:TASK_RETRY:";

    private static final String TASK_CANCEL_KEY_PREFIX =
            "ADMIN:ORDER_TIMEOUT:TASK_CANCEL:";

    private static final String COMPENSATION_SCAN_KEY_PREFIX =
            "ADMIN:ORDER_TIMEOUT:COMPENSATION_SCAN:";

    private static final String OP_RULE_UPDATE =
            "ORDER_TIMEOUT_RULE_UPDATE";

    private static final String OP_TASK_RETRY =
            "ORDER_TIMEOUT_TASK_RETRY";

    private static final String OP_TASK_CANCEL =
            "ORDER_TIMEOUT_TASK_CANCEL";

    private static final String OP_COMPENSATION_SCAN =
            "ORDER_TIMEOUT_COMPENSATION_SCAN";

    private static final String OUTBOX_EVENT_TYPE_REPUBLISH =
            "ORDER_TIMEOUT_REPUBLISH";

    private static final String REPUBLISH_EVENT_KEY_PREFIX =
            "ORDER_TIMEOUT_TASK_REPUBLISH:";

    private static final String REPUBLISH_MQ_KEYS_PREFIX =
            "ORDER_TIMEOUT_TASK:";

    private final AdminUserMapper adminUserMapper;

    private final OrderTimeoutRuleMapper orderTimeoutRuleMapper;

    private final OrderTimeoutTaskMapper orderTimeoutTaskMapper;

    private final OutboxEventMapper outboxEventMapper;

    private final OutboxEventCreateService outboxEventCreateService;

    private final IdempotentService idempotentService;

    private final AdminOperationLogService adminOperationLogService;

    private final OrderTimeoutRocketMqProperties rocketMqProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 查询规则
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public List<OrderTimeoutRuleVO> listRules() {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        LambdaQueryWrapper<OrderTimeoutRule> wrapper =
                new LambdaQueryWrapper<>();

        applyRuleDataScope(wrapper, adminUser);

        wrapper.orderByAsc(
                OrderTimeoutRule::getRuleCode
        );

        wrapper.orderByDesc(
                OrderTimeoutRule::getId
        );

        return orderTimeoutRuleMapper
                .selectList(wrapper)
                .stream()
                .map(this::toRuleVO)
                .toList();
    }

    // =========================================================
    // 2. 修改规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderTimeoutRuleVO updateRule(
            String ruleCode,
            OrderTimeoutRuleUpdateRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        String normalizedRuleCode =
                trimToNull(ruleCode);

        if (!StringUtils.hasText(normalizedRuleCode)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "规则编码不能为空"
            );
        }

        normalizeRuleUpdateRequest(request);
        validateRuleUpdateRequest(request);

        String idempotentKey =
                RULE_UPDATE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + normalizedRuleCode
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_RULE_UPDATE,

                                "operatorId",
                                adminUser.getId(),

                                "ruleCode",
                                normalizedRuleCode,

                                "timeoutMinutes",
                                request.getTimeoutMinutes(),

                                "timeoutAction",
                                request.getTimeoutAction(),

                                "ruleStatus",
                                request.getRuleStatus(),

                                "maxRetryCount",
                                request.getMaxRetryCount(),

                                "mqTopic",
                                defaultString(request.getMqTopic()),

                                "mqTag",
                                defaultString(request.getMqTag()),

                                "remark",
                                defaultString(request.getRemark())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ORDER_TIMEOUT_ADMIN_OPERATION
                        .getCode(),
                null,
                normalizedRuleCode,
                requestHash,
                null,
                adminUser.getId(),
                OrderTimeoutRuleVO.class,
                () -> doUpdateRule(
                        normalizedRuleCode,
                        request,
                        adminUser
                )
        );
    }

    private OrderTimeoutRuleVO doUpdateRule(
            String ruleCode,
            OrderTimeoutRuleUpdateRequest request,
            AdminUser adminUser) {

        OrderTimeoutRule rule =
                orderTimeoutRuleMapper
                        .selectByRuleCodeForUpdate(
                                ruleCode
                        );

        if (rule == null
                || isDeleted(rule.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_RULE_NOT_FOUND,
                    "订单超时规则不存在"
            );
        }

        checkRuleDataScope(rule, adminUser);

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OrderTimeoutRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderTimeoutRule::getId,
                rule.getId()
        );

        wrapper.eq(
                OrderTimeoutRule::getVersion,
                safeVersion(rule.getVersion())
        );

        wrapper.set(
                OrderTimeoutRule::getTimeoutMinutes,
                request.getTimeoutMinutes()
        );

        wrapper.set(
                OrderTimeoutRule::getTimeoutAction,
                request.getTimeoutAction()
        );

        wrapper.set(
                OrderTimeoutRule::getRuleStatus,
                request.getRuleStatus()
        );

        wrapper.set(
                OrderTimeoutRule::getMaxRetryCount,
                request.getMaxRetryCount()
        );

        wrapper.set(
                OrderTimeoutRule::getMqTopic,
                StringUtils.hasText(request.getMqTopic())
                        ? request.getMqTopic()
                        : rule.getMqTopic()
        );

        wrapper.set(
                OrderTimeoutRule::getMqTag,
                StringUtils.hasText(request.getMqTag())
                        ? request.getMqTag()
                        : rule.getMqTag()
        );

        wrapper.set(
                OrderTimeoutRule::getRemark,
                request.getRemark()
        );

        wrapper.set(
                OrderTimeoutRule::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutRule::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderTimeoutRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_RULE_STATUS_NOT_ALLOWED,
                    "订单超时规则已发生变化，请刷新后重试"
            );
        }

        recordOperationLogSafely(
                adminUser,
                OP_RULE_UPDATE,
                rule.getId(),
                rule.getRuleCode(),
                "修改订单超时规则"
        );

        OrderTimeoutRule updated =
                orderTimeoutRuleMapper.selectById(
                        rule.getId()
                );

        return toRuleVO(updated);
    }

    // =========================================================
    // 3. 分页查询任务
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<OrderTimeoutTaskPageVO> pageTasks(
            OrderTimeoutTaskPageQueryDTO queryDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeTaskPageQuery(queryDTO);

        LambdaQueryWrapper<OrderTimeoutTask> wrapper =
                new LambdaQueryWrapper<>();

        applyTaskDataScope(wrapper, adminUser);

        if (StringUtils.hasText(queryDTO.getTaskNo())) {
            wrapper.like(
                    OrderTimeoutTask::getTaskNo,
                    queryDTO.getTaskNo()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleCode())) {
            wrapper.eq(
                    OrderTimeoutTask::getRuleCode,
                    queryDTO.getRuleCode()
            );
        }

        if (StringUtils.hasText(queryDTO.getOrderNo())) {
            wrapper.like(
                    OrderTimeoutTask::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    OrderTimeoutTask::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getTaskStatus() != null) {
            if (!OrderTimeoutTaskStatusEnum.isValid(
                    queryDTO.getTaskStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "任务状态不合法"
                );
            }

            wrapper.eq(
                    OrderTimeoutTask::getTaskStatus,
                    queryDTO.getTaskStatus()
            );
        }

        if (queryDTO.getTimeoutAction() != null) {
            if (!OrderTimeoutActionEnum.isValid(
                    queryDTO.getTimeoutAction())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "超时动作不合法"
                );
            }

            wrapper.eq(
                    OrderTimeoutTask::getTimeoutAction,
                    queryDTO.getTimeoutAction()
            );
        }

        if (Boolean.TRUE.equals(
                queryDTO.getOnlyUnfinished())) {

            wrapper.notIn(
                    OrderTimeoutTask::getTaskStatus,
                    OrderTimeoutTaskStatusEnum.SUCCESS.getCode(),
                    OrderTimeoutTaskStatusEnum.DEAD_LETTER.getCode(),
                    OrderTimeoutTaskStatusEnum.CANCELLED.getCode(),
                    OrderTimeoutTaskStatusEnum.SKIPPED.getCode()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    OrderTimeoutTask::getTimeoutTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    OrderTimeoutTask::getTimeoutTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByAsc(
                OrderTimeoutTask::getTaskStatus
        );

        wrapper.orderByAsc(
                OrderTimeoutTask::getTimeoutTime
        );

        wrapper.orderByDesc(
                OrderTimeoutTask::getId
        );

        IPage<OrderTimeoutTask> page =
                orderTimeoutTaskMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<OrderTimeoutTaskPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toTaskPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 4. 查询任务详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public OrderTimeoutTaskDetailVO getTaskDetail(
            Long taskId) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        OrderTimeoutTask task =
                getExistingTask(taskId);

        checkTaskDataScope(task, adminUser);

        OutboxEvent outboxEvent = null;

        if (task.getOutboxEventId() != null) {
            outboxEvent =
                    outboxEventMapper.selectById(
                            task.getOutboxEventId()
                    );
        }

        return toTaskDetailVO(
                task,
                outboxEvent
        );
    }

    // =========================================================
    // 5. 补偿扫描
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TimeoutCompensationScanResultVO compensationScan(
            TimeoutCompensationScanRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeCompensationRequest(request);
        validateCompensationRequest(request);

        String idempotentKey =
                COMPENSATION_SCAN_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_COMPENSATION_SCAN,

                                "operatorId",
                                adminUser.getId(),

                                "beginTime",
                                request.getBeginTime(),

                                "endTime",
                                request.getEndTime(),

                                "limit",
                                request.getLimit(),

                                "remark",
                                defaultString(request.getRemark())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ORDER_TIMEOUT_ADMIN_OPERATION
                        .getCode(),
                null,
                "ORDER_TIMEOUT_COMPENSATION_SCAN",
                requestHash,
                null,
                adminUser.getId(),
                TimeoutCompensationScanResultVO.class,
                () -> doCompensationScan(
                        request,
                        adminUser
                )
        );
    }

    private TimeoutCompensationScanResultVO doCompensationScan(
            TimeoutCompensationScanRequest request,
            AdminUser adminUser) {

        LambdaQueryWrapper<OrderTimeoutTask> wrapper =
                new LambdaQueryWrapper<>();

        applyTaskDataScope(wrapper, adminUser);

        wrapper.in(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.WAITING.getCode(),
                OrderTimeoutTaskStatusEnum.FAILED.getCode()
        );

        wrapper.le(
                OrderTimeoutTask::getTimeoutTime,
                request.getEndTime()
        );

        wrapper.ge(
                OrderTimeoutTask::getTimeoutTime,
                request.getBeginTime()
        );

        wrapper.and(item -> item
                .isNull(OrderTimeoutTask::getNextRetryTime)
                .or()
                .le(
                        OrderTimeoutTask::getNextRetryTime,
                        LocalDateTime.now()
                )
        );

        wrapper.orderByAsc(
                OrderTimeoutTask::getTimeoutTime
        );

        wrapper.orderByAsc(
                OrderTimeoutTask::getId
        );

        Page<OrderTimeoutTask> page =
                orderTimeoutTaskMapper.selectPage(
                        new Page<>(
                                1,
                                request.getLimit()
                        ),
                        wrapper
                );

        int scannedCount =
                page.getRecords().size();

        int republishedCount = 0;
        int skippedCount = 0;
        int failedCount = 0;

        List<Long> taskIds =
                new ArrayList<>();

        for (OrderTimeoutTask item : page.getRecords()) {
            taskIds.add(item.getId());

            try {
                OrderTimeoutTask locked =
                        orderTimeoutTaskMapper
                                .selectByIdForUpdate(
                                        item.getId()
                                );

                if (locked == null
                        || isDeleted(locked.getDeleted())
                        || OrderTimeoutTaskStatusEnum.isFinished(
                        locked.getTaskStatus())) {

                    skippedCount++;
                    continue;
                }

                republishTask(
                        locked,
                        "SCAN:"
                                + request.getRequestId(),
                        adminUser.getId(),
                        "后台补偿扫描重新发布超时任务"
                );

                republishedCount++;

            } catch (Exception exception) {
                failedCount++;
            }
        }

        recordOperationLogSafely(
                adminUser,
                OP_COMPENSATION_SCAN,
                null,
                "ORDER_TIMEOUT_COMPENSATION_SCAN",
                "执行订单超时任务补偿扫描"
        );

        return TimeoutCompensationScanResultVO.builder()
                .beginTime(request.getBeginTime())
                .endTime(request.getEndTime())
                .scannedCount(scannedCount)
                .republishedCount(republishedCount)
                .skippedCount(skippedCount)
                .failedCount(failedCount)
                .taskIds(taskIds)
                .message(
                        "补偿扫描完成：扫描 "
                                + scannedCount
                                + " 条，重新发布 "
                                + republishedCount
                                + " 条，跳过 "
                                + skippedCount
                                + " 条，失败 "
                                + failedCount
                                + " 条"
                )
                .build();
    }

    // =========================================================
    // 6. 重试任务
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderTimeoutOperationResultVO retryTask(
            Long taskId,
            TimeoutTaskRetryRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeRetryRequest(request);
        validateTaskId(taskId);

        String idempotentKey =
                TASK_RETRY_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + taskId
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_TASK_RETRY,

                                "operatorId",
                                adminUser.getId(),

                                "taskId",
                                taskId,

                                "remark",
                                defaultString(request.getRemark())
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ORDER_TIMEOUT_ADMIN_OPERATION
                        .getCode(),
                taskId,
                String.valueOf(taskId),
                requestHash,
                null,
                adminUser.getId(),
                OrderTimeoutOperationResultVO.class,
                () -> doRetryTask(
                        taskId,
                        request,
                        adminUser
                )
        );
    }

    private OrderTimeoutOperationResultVO doRetryTask(
            Long taskId,
            TimeoutTaskRetryRequest request,
            AdminUser adminUser) {

        OrderTimeoutTask task =
                orderTimeoutTaskMapper
                        .selectByIdForUpdate(taskId);

        if (task == null
                || isDeleted(task.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_NOT_FOUND,
                    "订单超时任务不存在"
            );
        }

        checkTaskDataScope(task, adminUser);

        if (!OrderTimeoutTaskStatusEnum.canRetry(
                task.getTaskStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_STATUS_NOT_ALLOWED,
                    "当前任务状态不允许重试"
            );
        }

        OutboxEvent outboxEvent =
                republishTask(
                        task,
                        "RETRY:"
                                + request.getRequestId(),
                        adminUser.getId(),
                        StringUtils.hasText(request.getRemark())
                                ? request.getRemark()
                                : "管理员手动重试订单超时任务"
                );

        OrderTimeoutTask updated =
                orderTimeoutTaskMapper.selectById(
                        task.getId()
                );

        recordOperationLogSafely(
                adminUser,
                OP_TASK_RETRY,
                task.getId(),
                task.getTaskNo(),
                "重试订单超时任务"
        );

        return OrderTimeoutOperationResultVO.builder()
                .taskId(updated.getId())
                .taskNo(updated.getTaskNo())
                .orderId(updated.getOrderId())
                .orderNo(updated.getOrderNo())
                .taskStatus(updated.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum.getDesc(
                                updated.getTaskStatus()
                        )
                )
                .version(updated.getVersion())
                .operationTime(LocalDateTime.now())
                .message(
                        "订单超时任务已重新发布，outboxEventId="
                                + outboxEvent.getId()
                )
                .build();
    }

    // =========================================================
    // 7. 取消任务
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderTimeoutOperationResultVO cancelTask(
            Long taskId,
            TimeoutTaskCancelRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeCancelRequest(request);
        validateTaskId(taskId);

        String idempotentKey =
                TASK_CANCEL_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + taskId
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                OP_TASK_CANCEL,

                                "operatorId",
                                adminUser.getId(),

                                "taskId",
                                taskId,

                                "cancelReason",
                                request.getCancelReason()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .ORDER_TIMEOUT_ADMIN_OPERATION
                        .getCode(),
                taskId,
                String.valueOf(taskId),
                requestHash,
                null,
                adminUser.getId(),
                OrderTimeoutOperationResultVO.class,
                () -> doCancelTask(
                        taskId,
                        request,
                        adminUser
                )
        );
    }

    private OrderTimeoutOperationResultVO doCancelTask(
            Long taskId,
            TimeoutTaskCancelRequest request,
            AdminUser adminUser) {

        OrderTimeoutTask task =
                orderTimeoutTaskMapper
                        .selectByIdForUpdate(taskId);

        if (task == null
                || isDeleted(task.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_NOT_FOUND,
                    "订单超时任务不存在"
            );
        }

        checkTaskDataScope(task, adminUser);

        if (!OrderTimeoutTaskStatusEnum.canCancel(
                task.getTaskStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_STATUS_NOT_ALLOWED,
                    "当前任务状态不允许取消"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OrderTimeoutTask> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderTimeoutTask::getId,
                task.getId()
        );

        wrapper.eq(
                OrderTimeoutTask::getVersion,
                safeVersion(task.getVersion())
        );

        wrapper.in(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.WAITING.getCode(),
                OrderTimeoutTaskStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.CANCELLED.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getCancelUser,
                adminUser.getId()
        );

        wrapper.set(
                OrderTimeoutTask::getCancelTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getCancelReason,
                request.getCancelReason()
        );

        wrapper.set(
                OrderTimeoutTask::getProcessTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getProcessResult,
                "管理员取消订单超时任务"
        );

        wrapper.set(
                OrderTimeoutTask::getFailReason,
                null
        );

        wrapper.set(
                OrderTimeoutTask::getNextRetryTime,
                null
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderTimeoutTaskMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_CONCURRENT_CHANGED,
                    "订单超时任务状态已发生变化，请刷新后重试"
            );
        }

        cancelOutboxIfPossible(
                task.getOutboxEventId(),
                adminUser.getId()
        );

        OrderTimeoutTask updated =
                orderTimeoutTaskMapper.selectById(
                        task.getId()
                );

        recordOperationLogSafely(
                adminUser,
                OP_TASK_CANCEL,
                task.getId(),
                task.getTaskNo(),
                "取消订单超时任务"
        );

        return OrderTimeoutOperationResultVO.builder()
                .taskId(updated.getId())
                .taskNo(updated.getTaskNo())
                .orderId(updated.getOrderId())
                .orderNo(updated.getOrderNo())
                .taskStatus(updated.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum.getDesc(
                                updated.getTaskStatus()
                        )
                )
                .version(updated.getVersion())
                .operationTime(now)
                .message("订单超时任务已取消")
                .build();
    }

    // =========================================================
    // 重新发布任务
    // =========================================================

    private OutboxEvent republishTask(
            OrderTimeoutTask task,
            String eventKeySuffix,
            Long operatorId,
            String reason) {

        LocalDateTime now =
                LocalDateTime.now();

        String topic =
                StringUtils.hasText(task.getRocketmqTopic())
                        ? task.getRocketmqTopic()
                        : rocketMqProperties.getTopic();

        String tag =
                StringUtils.hasText(task.getRocketmqTag())
                        ? task.getRocketmqTag()
                        : rocketMqProperties.getTag();

        OrderTimeoutMessage message =
                OrderTimeoutMessage.builder()
                        .taskId(task.getId())
                        .taskNo(task.getTaskNo())
                        .ruleCode(task.getRuleCode())
                        .orderId(task.getOrderId())
                        .orderNo(task.getOrderNo())
                        .userId(task.getUserId())
                        .timeoutTime(task.getTimeoutTime())
                        .timeoutAction(task.getTimeoutAction())
                        .build();

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();

        command.setSchoolId(task.getSchoolId());
        command.setCampusId(task.getCampusId());

        command.setEventKey(
                REPUBLISH_EVENT_KEY_PREFIX
                        + task.getId()
                        + ":"
                        + eventKeySuffix
        );

        command.setEventType(
                OUTBOX_EVENT_TYPE_REPUBLISH
        );

        command.setAggregateType(
                OutboxAggregateTypeConstant
                        .ORDER_TIMEOUT_TASK
        );

        command.setAggregateId(task.getId());
        command.setAggregateNo(task.getTaskNo());

        command.setMqTopic(topic);
        command.setMqTag(tag);

        command.setMqKeys(
                REPUBLISH_MQ_KEYS_PREFIX
                        + task.getId()
                        + ":"
                        + eventKeySuffix
        );

        command.setPayload(message);

        /*
         * 补偿/手动重试不再等原 timeoutTime，直接尽快投递。
         */
        command.setScheduledTime(
                now.plusSeconds(1)
        );

        command.setMaxRetryCount(
                task.getMaxRetryCount() == null
                        ? rocketMqProperties.getMaxPublishRetryCount()
                        : task.getMaxRetryCount()
        );

        command.setOperatorId(operatorId);

        OutboxEvent outboxEvent =
                outboxEventCreateService
                        .createOrGetEvent(command);

        LambdaUpdateWrapper<OrderTimeoutTask> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderTimeoutTask::getId,
                task.getId()
        );

        wrapper.eq(
                OrderTimeoutTask::getVersion,
                safeVersion(task.getVersion())
        );

        wrapper.in(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.WAITING.getCode(),
                OrderTimeoutTaskStatusEnum.FAILED.getCode(),
                OrderTimeoutTaskStatusEnum.DEAD_LETTER.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.WAITING.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getProcessResult,
                reason
        );

        wrapper.set(
                OrderTimeoutTask::getFailReason,
                null
        );

        wrapper.set(
                OrderTimeoutTask::getNextRetryTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getOutboxEventId,
                outboxEvent.getId()
        );

        wrapper.set(
                OrderTimeoutTask::getRocketmqMessageId,
                null
        );

        wrapper.set(
                OrderTimeoutTask::getRocketmqTopic,
                topic
        );

        wrapper.set(
                OrderTimeoutTask::getRocketmqTag,
                tag
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateUser,
                operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                orderTimeoutTaskMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_CONCURRENT_CHANGED,
                    "订单超时任务重新发布失败，请刷新后重试"
            );
        }

        return outboxEvent;
    }

    private void cancelOutboxIfPossible(
            Long outboxEventId,
            Long operatorId) {

        if (outboxEventId == null) {
            return;
        }

        OutboxEvent outboxEvent =
                outboxEventMapper.selectByIdForUpdate(
                        outboxEventId
                );

        if (outboxEvent == null
                || isDeleted(outboxEvent.getDeleted())) {
            return;
        }

        boolean canCancel =
                OutboxEventStatusEnum.WAITING
                        .getCode()
                        .equals(outboxEvent.getEventStatus())
                        || OutboxEventStatusEnum.FAILED
                        .getCode()
                        .equals(outboxEvent.getEventStatus());

        if (!canCancel) {
            return;
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OutboxEvent> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OutboxEvent::getId,
                outboxEvent.getId()
        );

        wrapper.eq(
                OutboxEvent::getVersion,
                safeVersion(outboxEvent.getVersion())
        );

        wrapper.in(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.WAITING.getCode(),
                OutboxEventStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.CANCELLED.getCode()
        );

        wrapper.set(
                OutboxEvent::getFailReason,
                "关联订单超时任务已被管理员取消"
        );

        wrapper.set(
                OutboxEvent::getUpdateTime,
                now
        );

        wrapper.set(
                OutboxEvent::getUpdateUser,
                operatorId
        );

        wrapper.setSql(
                "version = version + 1"
        );

        outboxEventMapper.update(
                null,
                wrapper
        );
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private OrderTimeoutRuleVO toRuleVO(
            OrderTimeoutRule rule) {

        return OrderTimeoutRuleVO.builder()
                .id(rule.getId())
                .schoolId(rule.getSchoolId())
                .campusId(rule.getCampusId())
                .ruleCode(rule.getRuleCode())
                .ruleName(rule.getRuleName())
                .triggerOrderStatus(
                        rule.getTriggerOrderStatus()
                )
                .triggerOrderStatusText(
                        orderStatusText(
                                rule.getTriggerOrderStatus()
                        )
                )
                .triggerPayStatus(
                        rule.getTriggerPayStatus()
                )
                .triggerPayStatusText(
                        payStatusText(
                                rule.getTriggerPayStatus()
                        )
                )
                .triggerFundStatus(
                        rule.getTriggerFundStatus()
                )
                .triggerFundStatusText(
                        fundStatusText(
                                rule.getTriggerFundStatus()
                        )
                )
                .timeoutMinutes(
                        rule.getTimeoutMinutes()
                )
                .timeoutAction(
                        rule.getTimeoutAction()
                )
                .timeoutActionText(
                        OrderTimeoutActionEnum.getDesc(
                                rule.getTimeoutAction()
                        )
                )
                .ruleStatus(
                        rule.getRuleStatus()
                )
                .ruleStatusText(
                        OrderTimeoutRuleStatusEnum.getDesc(
                                rule.getRuleStatus()
                        )
                )
                .mqTopic(rule.getMqTopic())
                .mqTag(rule.getMqTag())
                .maxRetryCount(
                        rule.getMaxRetryCount()
                )
                .remark(rule.getRemark())
                .version(rule.getVersion())
                .createTime(rule.getCreateTime())
                .updateTime(rule.getUpdateTime())
                .build();
    }

    private OrderTimeoutTaskPageVO toTaskPageVO(
            OrderTimeoutTask task) {

        return OrderTimeoutTaskPageVO.builder()
                .taskId(task.getId())
                .taskNo(task.getTaskNo())
                .ruleCode(task.getRuleCode())
                .orderId(task.getOrderId())
                .orderNo(task.getOrderNo())
                .userId(task.getUserId())
                .runnerId(task.getRunnerId())
                .timeoutMinutes(
                        task.getTimeoutMinutes()
                )
                .timeoutTime(task.getTimeoutTime())
                .timeoutAction(
                        task.getTimeoutAction()
                )
                .timeoutActionText(
                        OrderTimeoutActionEnum.getDesc(
                                task.getTimeoutAction()
                        )
                )
                .taskStatus(task.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum.getDesc(
                                task.getTaskStatus()
                        )
                )
                .processTime(task.getProcessTime())
                .processResult(task.getProcessResult())
                .failReason(task.getFailReason())
                .retryCount(task.getRetryCount())
                .maxRetryCount(task.getMaxRetryCount())
                .nextRetryTime(task.getNextRetryTime())
                .rocketmqTopic(task.getRocketmqTopic())
                .rocketmqTag(task.getRocketmqTag())
                .rocketmqMessageId(
                        task.getRocketmqMessageId()
                )
                .createTime(task.getCreateTime())
                .updateTime(task.getUpdateTime())
                .build();
    }

    private OrderTimeoutTaskDetailVO toTaskDetailVO(
            OrderTimeoutTask task,
            OutboxEvent outboxEvent) {

        return OrderTimeoutTaskDetailVO.builder()
                .taskId(task.getId())
                .schoolId(task.getSchoolId())
                .campusId(task.getCampusId())
                .taskNo(task.getTaskNo())
                .ruleCode(task.getRuleCode())
                .orderId(task.getOrderId())
                .orderNo(task.getOrderNo())
                .userId(task.getUserId())
                .runnerId(task.getRunnerId())
                .originOrderStatus(
                        task.getOriginOrderStatus()
                )
                .originOrderStatusText(
                        orderStatusText(
                                task.getOriginOrderStatus()
                        )
                )
                .originPayStatus(
                        task.getOriginPayStatus()
                )
                .originPayStatusText(
                        payStatusText(
                                task.getOriginPayStatus()
                        )
                )
                .originFundStatus(
                        task.getOriginFundStatus()
                )
                .originFundStatusText(
                        fundStatusText(
                                task.getOriginFundStatus()
                        )
                )
                .timeoutMinutes(
                        task.getTimeoutMinutes()
                )
                .timeoutTime(task.getTimeoutTime())
                .timeoutAction(
                        task.getTimeoutAction()
                )
                .timeoutActionText(
                        OrderTimeoutActionEnum.getDesc(
                                task.getTimeoutAction()
                        )
                )
                .taskStatus(task.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum.getDesc(
                                task.getTaskStatus()
                        )
                )
                .processTime(task.getProcessTime())
                .processResult(task.getProcessResult())
                .failReason(task.getFailReason())
                .retryCount(task.getRetryCount())
                .maxRetryCount(task.getMaxRetryCount())
                .nextRetryTime(task.getNextRetryTime())
                .outboxEventId(task.getOutboxEventId())
                .rocketmqMessageId(
                        task.getRocketmqMessageId()
                )
                .rocketmqTopic(task.getRocketmqTopic())
                .rocketmqTag(task.getRocketmqTag())
                .cancelUser(task.getCancelUser())
                .cancelTime(task.getCancelTime())
                .cancelReason(task.getCancelReason())
                .version(task.getVersion())
                .createTime(task.getCreateTime())
                .updateTime(task.getUpdateTime())
                .outboxEvent(toOutboxEventVO(outboxEvent))
                .build();
    }

    private OutboxEventVO toOutboxEventVO(
            OutboxEvent event) {

        if (event == null
                || isDeleted(event.getDeleted())) {
            return null;
        }

        return OutboxEventVO.builder()
                .eventId(event.getId())
                .eventNo(event.getEventNo())
                .eventKey(event.getEventKey())
                .eventType(event.getEventType())
                .aggregateType(event.getAggregateType())
                .aggregateId(event.getAggregateId())
                .aggregateNo(event.getAggregateNo())
                .mqTopic(event.getMqTopic())
                .mqTag(event.getMqTag())
                .mqKeys(event.getMqKeys())
                .eventStatus(event.getEventStatus())
                .eventStatusText(
                        OutboxEventStatusEnum.getDesc(
                                event.getEventStatus()
                        )
                )
                .scheduledTime(event.getScheduledTime())
                .publishedTime(event.getPublishedTime())
                .retryCount(event.getRetryCount())
                .maxRetryCount(event.getMaxRetryCount())
                .nextRetryTime(event.getNextRetryTime())
                .rocketmqMessageId(
                        event.getRocketmqMessageId()
                )
                .failReason(event.getFailReason())
                .build();
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeRuleUpdateRequest(
            OrderTimeoutRuleUpdateRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "修改规则请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setMqTopic(
                trimToNull(request.getMqTopic())
        );

        request.setMqTag(
                trimToNull(request.getMqTag())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );
    }

    private void validateRuleUpdateRequest(
            OrderTimeoutRuleUpdateRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getTimeoutMinutes() == null
                || request.getTimeoutMinutes() < 1
                || request.getTimeoutMinutes() > 1440) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "超时时间必须在1到1440分钟之间"
            );
        }

        if (!OrderTimeoutActionEnum.isValid(
                request.getTimeoutAction())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "超时动作不合法"
            );
        }

        if (!OrderTimeoutRuleStatusEnum.isValid(
                request.getRuleStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "规则状态不合法"
            );
        }

        if (request.getMaxRetryCount() == null
                || request.getMaxRetryCount() < 0
                || request.getMaxRetryCount() > 20) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "最大重试次数必须在0到20之间"
            );
        }
    }

    private void normalizeTaskPageQuery(
            OrderTimeoutTaskPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(
                    (long) DEFAULT_PAGE_NO
            );
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(
                    (long) DEFAULT_PAGE_SIZE
            );
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(
                    (long) MAX_PAGE_SIZE
            );
        }

        queryDTO.setTaskNo(
                trimToNull(queryDTO.getTaskNo())
        );

        queryDTO.setRuleCode(
                trimToNull(queryDTO.getRuleCode())
        );

        queryDTO.setOrderNo(
                trimToNull(queryDTO.getOrderNo())
        );
    }

    private void normalizeCompensationRequest(
            TimeoutCompensationScanRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "补偿扫描请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );

        if (request.getLimit() == null
                || request.getLimit() < 1) {

            request.setLimit(
                    DEFAULT_SCAN_LIMIT
            );
        }

        if (request.getLimit() > MAX_SCAN_LIMIT) {
            request.setLimit(
                    MAX_SCAN_LIMIT
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        if (request.getEndTime() == null) {
            request.setEndTime(now);
        }

        if (request.getBeginTime() == null) {
            int windowMinutes =
                    rocketMqProperties
                            .getCompensationScanWindowMinutes() == null
                            ? 120
                            : rocketMqProperties
                            .getCompensationScanWindowMinutes();

            request.setBeginTime(
                    request.getEndTime()
                            .minusMinutes(windowMinutes)
            );
        }
    }

    private void validateCompensationRequest(
            TimeoutCompensationScanRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getBeginTime() == null
                || request.getEndTime() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "补偿扫描时间范围不能为空"
            );
        }

        if (request.getBeginTime()
                .isAfter(request.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "补偿扫描开始时间不能晚于结束时间"
            );
        }
    }

    private void normalizeRetryRequest(
            TimeoutTaskRetryRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "重试请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );

        validateRequestId(
                request.getRequestId()
        );
    }

    private void normalizeCancelRequest(
            TimeoutTaskCancelRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setCancelReason(
                trimToNull(request.getCancelReason())
        );

        validateRequestId(
                request.getRequestId()
        );

        if (!StringUtils.hasText(
                request.getCancelReason())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因不能为空"
            );
        }
    }

    private void validateTaskId(Long taskId) {
        if (taskId == null || taskId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "任务ID不合法"
            );
        }
    }

    private void validateRequestId(String requestId) {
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

    // =========================================================
    // 数据权限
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
                Long.valueOf(loginId.toString());

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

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

    private boolean isSuperAdmin(
            AdminUser adminUser) {

        return SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag()
        );
    }

    private Long adminSchoolId(
            AdminUser adminUser) {

        return adminUser.getSchoolId() == null
                ? DEFAULT_SCHOOL_ID
                : adminUser.getSchoolId();
    }

    private Long adminCampusId(
            AdminUser adminUser) {

        return adminUser.getCampusId() == null
                ? DEFAULT_CAMPUS_ID
                : adminUser.getCampusId();
    }

    private void applyRuleDataScope(
            LambdaQueryWrapper<OrderTimeoutRule> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                OrderTimeoutRule::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                OrderTimeoutRule::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void applyTaskDataScope(
            LambdaQueryWrapper<OrderTimeoutTask> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                OrderTimeoutTask::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                OrderTimeoutTask::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void checkRuleDataScope(
            OrderTimeoutRule rule,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(rule.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(rule.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该订单超时规则"
            );
        }
    }

    private void checkTaskDataScope(
            OrderTimeoutTask task,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(task.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(task.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该订单超时任务"
            );
        }
    }

    private OrderTimeoutTask getExistingTask(
            Long taskId) {

        validateTaskId(taskId);

        OrderTimeoutTask task =
                orderTimeoutTaskMapper.selectById(
                        taskId
                );

        if (task == null
                || isDeleted(task.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_NOT_FOUND,
                    "订单超时任务不存在"
            );
        }

        return task;
    }

    // =========================================================
    // 文本转换
    // =========================================================

    private String orderStatusText(
            Integer status) {

        if (status == null) {
            return "";
        }

        for (OrderStatusEnum item
                : OrderStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "";
    }

    private String payStatusText(
            Integer status) {

        if (status == null) {
            return "";
        }

        return switch (status) {
            case 0 -> "未支付";
            case 1 -> "已支付";
            case 2 -> "已退款";
            case 3 -> "支付关闭";
            default -> "";
        };
    }

    private String fundStatusText(
            Integer status) {

        if (status == null) {
            return "";
        }

        return switch (status) {
            case 0 -> "未冻结";
            case 1 -> "已冻结";
            case 2 -> "已结算";
            case 3 -> "已退款";
            case 4 -> "已关闭";
            default -> "";
        };
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hash =
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private void recordOperationLogSafely(
            AdminUser adminUser,
            String operationType,
            Long bizId,
            String bizNo,
            String operationDesc) {

        try {
            adminOperationLogService.recordSuccess(
                    adminUser,
                    "ORDER_TIMEOUT",
                    operationType,
                    bizId,
                    bizNo,
                    operationDesc,
                    null
            );
        } catch (Exception ignored) {
            /*
             * 操作日志失败不能影响主业务。
             */
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}