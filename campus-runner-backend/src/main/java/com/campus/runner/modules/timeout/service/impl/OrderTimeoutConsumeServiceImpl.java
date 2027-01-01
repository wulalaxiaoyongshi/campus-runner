package com.campus.runner.modules.timeout.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.monitor.dto.BusinessAlertCreateCommand;
import com.campus.runner.modules.monitor.enums.AlertLevelEnum;
import com.campus.runner.modules.monitor.enums.AlertTypeEnum;
import com.campus.runner.modules.monitor.service.BusinessAlertCreateService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import com.campus.runner.modules.timeout.entity.MqConsumeRecord;
import com.campus.runner.modules.timeout.entity.OrderTimeoutTask;
import com.campus.runner.modules.timeout.enums.MqConsumeStatusEnum;
import com.campus.runner.modules.timeout.enums.OrderTimeoutActionEnum;
import com.campus.runner.modules.timeout.enums.OrderTimeoutTaskStatusEnum;
import com.campus.runner.modules.timeout.mapper.MqConsumeRecordMapper;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.campus.runner.modules.timeout.mq.OrderTimeoutMessage;
import com.campus.runner.modules.timeout.service.OrderTimeoutConsumeService;
import com.campus.runner.modules.timeout.vo.OrderTimeoutConsumeResultVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * 订单超时消息消费服务实现。
 *
 * 核心原则：
 * 1. RocketMQ 消息只作为“到点触发器”。
 * 2. 是否关闭订单必须以 MySQL 最新订单状态为准。
 * 3. 消费者必须允许 RocketMQ 重复投递。
 * 4. 消费幂等通过 mq_consume_record.consume_key 保证。
 * 5. 任务抢占通过 order_timeout_task.task_status + version 保证。
 * 6. 订单关闭通过 campus_order.order_status/pay_status/fund_status/version 条件更新保证。
 *
 * 为什么使用 TransactionTemplate：
 * 1. 正常消费在一个事务里完成。
 * 2. 如果中途异常，正常消费事务回滚。
 * 3. 失败记录、任务失败状态、业务告警在独立逻辑里补偿记录。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderTimeoutConsumeServiceImpl
        implements OrderTimeoutConsumeService {

    private static final Long NOT_DELETED = 0L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    /**
     * 支付状态：0 未支付。
     *
     * 你的 campus_order 表注释：
     * pay_status：0未支付，1已支付，2已退款，3支付关闭。
     */
    private static final Integer PAY_STATUS_UNPAID = 0;

    /**
     * 支付状态：3 支付关闭。
     */
    private static final Integer PAY_STATUS_CLOSED = 3;

    /**
     * 资金状态：0 未冻结。
     *
     * 你的 campus_order 表注释：
     * fund_status：0未冻结，1已冻结，2已结算，3已退款，4已关闭。
     */
    private static final Integer FUND_STATUS_UNFROZEN = 0;

    /**
     * 资金状态：4 已关闭。
     */
    private static final Integer FUND_STATUS_CLOSED = 4;

    /**
     * order_status_log.event_type：11 关闭。
     *
     * 你的 order_status_log 表注释：
     * 事件类型：1创建订单，2支付成功，3接单，4取件，5开始配送，
     * 6送达，7确认完成，8取消，9投诉，10管理员介入，11关闭。
     */
    private static final Integer ORDER_EVENT_TYPE_CLOSE = 11;

    /**
     * order_status_log.operator_type：4 系统。
     */
    private static final Integer OPERATOR_TYPE_SYSTEM = 4;

    private static final String BIZ_TYPE_ORDER_TIMEOUT_TASK =
            "ORDER_TIMEOUT_TASK";

    private static final String ALERT_SOURCE_MODULE =
            "timeout";

    private static final int MAX_FAIL_REASON_LENGTH = 1000;

    private final ObjectMapper objectMapper;

    private final TransactionTemplate transactionTemplate;

    private final MqConsumeRecordMapper mqConsumeRecordMapper;

    private final OrderTimeoutTaskMapper orderTimeoutTaskMapper;
    private final OutboxEventMapper outboxEventMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final OrderStatusLogMapper orderStatusLogMapper;

    private final BusinessAlertCreateService businessAlertCreateService;

    private final OrderTimeoutRocketMqProperties properties;

    /**
     * P08 推荐生命周期联动服务。
     *
     * 用于订单支付超时自动关闭后：
     * 1. 让该订单相关推荐记录过期；
     * 2. 清理跑腿员推荐缓存；
     * 3. 清理订单候选缓存；
     * 4. 清理订单派单锁。
     */
    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;

    @Override
    public OrderTimeoutConsumeResultVO consume(
            MessageExt messageExt) {

        LocalDateTime consumeTime =
                LocalDateTime.now();

        String topic =
                messageExt == null
                        ? null
                        : messageExt.getTopic();

        String tag =
                messageExt == null
                        ? null
                        : messageExt.getTags();

        String messageId =
                messageExt == null
                        ? null
                        : messageExt.getMsgId();

        String messageKeys =
                messageExt == null
                        ? null
                        : messageExt.getKeys();

        String body =
                parseBody(messageExt);

        OrderTimeoutMessage message =
                parseMessageBody(body);

        String consumeKey =
                buildConsumeKey(
                        topic,
                        messageKeys,
                        messageId,
                        message
                );

        try {
            return transactionTemplate.execute(status -> {
                try {
                    return doConsumeInTransaction(messageExt, message, consumeKey, consumeTime);
                } catch (DeferralUnavailable failure) {
                    throw failure;
                } catch (RuntimeException failure) {
                    throw new ConsumptionFailure(failure);
                }
            });
        } catch (ConsumptionFailure rolledBack) {
            // Only compensate a failed callback after rollback. A transaction manager
            // failure (including uncertain commit) must escape to the listener.
            RuntimeException exception = rolledBack.failure;

            log.error(
                    "订单超时消息消费失败，consumeKey={}, messageId={}, body={}",
                    consumeKey,
                    messageId,
                    body,
                    exception
            );

            recordFailureSafely(
                    message,
                    topic,
                    tag,
                    messageId,
                    messageKeys,
                    consumeKey,
                    exception
            );

            createFailureAlertSafely(
                    message,
                    exception
            );

            return OrderTimeoutConsumeResultVO.builder()
                    .success(false)
                    .skipped(false)
                    .orderClosed(false)
                    .taskId(message == null ? null : message.getTaskId())
                    .taskNo(message == null ? null : message.getTaskNo())
                    .orderId(message == null ? null : message.getOrderId())
                    .orderNo(message == null ? null : message.getOrderNo())
                    .taskStatus(null)
                    .taskStatusText(null)
                    .orderStatus(null)
                    .orderStatusText(null)
                    .consumeKey(consumeKey)
                    .messageId(messageId)
                    .messageKeys(messageKeys)
                    .consumeTime(consumeTime)
                    .message("订单超时消息消费失败：" + exception.getMessage())
                    .build();
        }
    }

    /**
     * 正常消费事务。
     *
     * 事务内包含：
     * 1. 锁定业务任务，提前消息持久化延后投递，其余消息检查消费幂等记录；
     * 2. 任务状态抢占；
     * 3. 订单状态二次校验；
     * 4. 条件关闭订单；
     * 5. 写订单状态日志；
     * 6. 更新任务状态；
     * 7. 标记消费成功。
     */
    private OrderTimeoutConsumeResultVO doConsumeInTransaction(
            MessageExt messageExt,
            OrderTimeoutMessage message,
            String consumeKey,
            LocalDateTime consumeTime) {

        validateMessage(messageExt, message, consumeKey);

        String topic =
                messageExt.getTopic();

        String tag =
                messageExt.getTags();

        String messageId =
                messageExt.getMsgId();

        String messageKeys =
                messageExt.getKeys();

        OrderTimeoutTask task = getRequiredTaskForUpdate(message.getTaskId());
        boolean finished = OrderTimeoutTaskStatusEnum.isFinished(task.getTaskStatus());
        if (!finished && task.getTimeoutTime() != null
                && task.getTimeoutTime().isAfter(LocalDateTime.now().plusSeconds(3))) {
            deferDelivery(task);
            return buildResult(true, true, false, task, null, consumeKey, messageId,
                    messageKeys, consumeTime, "未到超时时间，已持久化到期投递安排");
        }

        /*
         * 创建或检查消费幂等记录。
         *
         * 如果 consumeKey 已存在：
         * - SUCCESS：通常直接跳过。兼容旧版本提前 ACK 后仍 WAITING 的同一任务。
         * - FAILED：允许再次进入处理。
         * - PROCESSING：理论上很少见，直接跳过避免并发重复处理。
         */
        int insertRows =
                mqConsumeRecordMapper.tryInsertProcessing(
                        properties.getConsumerGroup(),
                        topic,
                        tag,
                        messageId,
                        messageKeys,
                        consumeKey,
                        BIZ_TYPE_ORDER_TIMEOUT_TASK,
                        message.getTaskId(),
                        message.getTaskNo()
                );

        if (insertRows == 0) {
            MqConsumeRecord existing =
                    mqConsumeRecordMapper
                            .selectByConsumeKeyForUpdate(
                                    consumeKey
                            );

            boolean legacyWaitingTask = existing != null
                    && task.getId().equals(existing.getBizId())
                    && OrderTimeoutTaskStatusEnum.WAITING.getCode().equals(task.getTaskStatus());
            if (existing != null
                    && MqConsumeStatusEnum.SUCCESS
                    .getCode()
                    .equals(existing.getConsumeStatus())
                    && !legacyWaitingTask) {

                return OrderTimeoutConsumeResultVO.builder()
                        .success(true)
                        .skipped(true)
                        .orderClosed(false)
                        .taskId(message.getTaskId())
                        .taskNo(message.getTaskNo())
                        .orderId(message.getOrderId())
                        .orderNo(message.getOrderNo())
                        .consumeKey(consumeKey)
                        .messageId(messageId)
                        .messageKeys(messageKeys)
                        .consumeTime(consumeTime)
                        .message("消息已消费成功，本次重复投递跳过")
                        .build();
            }

            if (existing != null
                    && MqConsumeStatusEnum.PROCESSING
                    .getCode()
                    .equals(existing.getConsumeStatus())) {

                return OrderTimeoutConsumeResultVO.builder()
                        .success(true)
                        .skipped(true)
                        .orderClosed(false)
                        .taskId(message.getTaskId())
                        .taskNo(message.getTaskNo())
                        .orderId(message.getOrderId())
                        .orderNo(message.getOrderNo())
                        .consumeKey(consumeKey)
                        .messageId(messageId)
                        .messageKeys(messageKeys)
                        .consumeTime(consumeTime)
                        .message("消息正在处理中，本次重复投递跳过")
                        .build();
            }
        }

        /*
         * 任务已终态，直接跳过并标记消费成功。
         */
        if (finished) {

            mqConsumeRecordMapper.markSuccess(
                    consumeKey
            );

            return buildResult(
                    true,
                    true,
                    false,
                    task,
                    null,
                    consumeKey,
                    messageId,
                    messageKeys,
                    consumeTime,
                    "超时任务已是终态，本次消息跳过"
            );
        }

        /*
         * 抢占任务：WAITING / FAILED -> PROCESSING。
         */
        task =
                acquireTaskProcessing(task);

        OrderTimeoutConsumeResultVO result =
                processAcquiredTask(
                        task,
                        consumeKey,
                        messageId,
                        messageKeys,
                        consumeTime
                );

        mqConsumeRecordMapper.markSuccess(
                consumeKey
        );

        return result;
    }

    /**
     * 处理已经抢占到的任务。
     */
    private OrderTimeoutConsumeResultVO processAcquiredTask(
            OrderTimeoutTask task,
            String consumeKey,
            String messageId,
            String messageKeys,
            LocalDateTime consumeTime) {

        Integer action =
                task.getTimeoutAction();

        if (OrderTimeoutActionEnum.RECORD_ONLY
                .getCode()
                .equals(action)) {

            markTaskSkipped(
                    task,
                    "规则配置为仅记录任务，不执行关闭或告警"
            );

            OrderTimeoutTask updated =
                    orderTimeoutTaskMapper.selectById(
                            task.getId()
                    );

            return buildResult(
                    true,
                    true,
                    false,
                    updated,
                    null,
                    consumeKey,
                    messageId,
                    messageKeys,
                    consumeTime,
                    "仅记录任务，已跳过业务处理"
            );
        }

        if (OrderTimeoutActionEnum.ALERT_ONLY
                .getCode()
                .equals(action)) {

            createTimeoutAlert(
                    task,
                    "订单超时规则配置为仅生成告警"
            );

            markTaskSuccess(
                    task,
                    "订单超时仅生成告警，任务处理成功"
            );

            OrderTimeoutTask updated =
                    orderTimeoutTaskMapper.selectById(
                            task.getId()
                    );

            return buildResult(
                    true,
                    false,
                    false,
                    updated,
                    null,
                    consumeKey,
                    messageId,
                    messageKeys,
                    consumeTime,
                    "订单超时告警已生成"
            );
        }

        if (!OrderTimeoutActionEnum.AUTO_CLOSE_ORDER
                .getCode()
                .equals(action)) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_STATUS_NOT_ALLOWED,
                    "不支持的订单超时动作"
            );
        }

        return autoCloseOrderIfNecessary(
                task,
                consumeKey,
                messageId,
                messageKeys,
                consumeTime
        );
    }

    /**
     * 自动关闭仍未支付的订单。
     */
    private OrderTimeoutConsumeResultVO autoCloseOrderIfNecessary(
            OrderTimeoutTask task,
            String consumeKey,
            String messageId,
            String messageKeys,
            LocalDateTime consumeTime) {

        CampusOrder order =
                campusOrderMapper.selectById(
                        task.getOrderId()
                );

        if (order == null
                || isDeleted(order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在，无法执行超时自动关闭"
            );
        }

        /*
         * 如果订单状态已经变化，说明用户已支付、取消或管理员处理过。
         * 这是正常场景，不算失败，任务标记为 SKIPPED。
         */
        if (!canAutoClose(order)) {

            markTaskSkipped(
                    task,
                    "订单状态已变化，无需超时关闭"
            );

            OrderTimeoutTask updated =
                    orderTimeoutTaskMapper.selectById(
                            task.getId()
                    );

            return buildResult(
                    true,
                    true,
                    false,
                    updated,
                    order,
                    consumeKey,
                    messageId,
                    messageKeys,
                    consumeTime,
                    "订单状态已变化，超时任务跳过"
            );
        }

        Integer oldOrderVersion =
                order.getVersion() == null
                        ? 0
                        : order.getVersion();

        LocalDateTime now =
                LocalDateTime.now();

        String closeReason =
                "订单创建后超过 "
                        + task.getTimeoutMinutes()
                        + " 分钟仍未支付，系统自动关闭";

        LambdaUpdateWrapper<CampusOrder> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        updateWrapper.eq(
                CampusOrder::getVersion,
                oldOrderVersion
        );

        updateWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_PAY.getCode()
        );

        updateWrapper.eq(
                CampusOrder::getPayStatus,
                PAY_STATUS_UNPAID
        );

        updateWrapper.eq(
                CampusOrder::getFundStatus,
                FUND_STATUS_UNFROZEN
        );

        updateWrapper.isNull(
                CampusOrder::getRunnerId
        );

        updateWrapper.eq(
                CampusOrder::getDeleted,
                NOT_DELETED
        );

        updateWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.CLOSED.getCode()
        );

        updateWrapper.set(
                CampusOrder::getPayStatus,
                PAY_STATUS_CLOSED
        );

        updateWrapper.set(
                CampusOrder::getFundStatus,
                FUND_STATUS_CLOSED
        );

        updateWrapper.set(
                CampusOrder::getCloseReason,
                closeReason
        );

        updateWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        updateWrapper.set(
                CampusOrder::getUpdateUser,
                SYSTEM_OPERATOR_ID
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                campusOrderMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {

            markTaskSkipped(
                    task,
                    "订单状态并发变化，超时关闭跳过"
            );

            OrderTimeoutTask updated =
                    orderTimeoutTaskMapper.selectById(
                            task.getId()
                    );

            return buildResult(
                    true,
                    true,
                    false,
                    updated,
                    null,
                    consumeKey,
                    messageId,
                    messageKeys,
                    consumeTime,
                    "订单状态并发变化，超时任务跳过"
            );
        }

        saveSystemCloseStatusLog(
                order,
                closeReason
        );

        markTaskSuccess(
                task,
                "订单超时自动关闭成功"
        );

        CampusOrder updatedOrder =
                campusOrderMapper.selectById(
                        order.getId()
                );

        OrderTimeoutTask updatedTask =
                orderTimeoutTaskMapper.selectById(
                        task.getId()
                );
        /*
         * P08 推荐生命周期：
         * 支付超时自动关闭订单后，这个订单不能继续出现在推荐列表里。
         *
         * 虽然 WAIT_PAY 订单正常不会被推荐，
         * 但这里做兜底清理，防止异常推荐记录、候选缓存、派单锁残留。
         *
         * 当前方法在 TransactionTemplate 的事务中执行，
         * 所以推荐记录状态更新、Redis 缓存清理会和超时关闭逻辑一起执行。
         */
        dispatchRecommendationLifecycleService.afterOrderNoLongerRecommendable(
                updatedOrder.getId()
        );

        return buildResult(
                true,
                false,
                true,
                updatedTask,
                updatedOrder,
                consumeKey,
                messageId,
                messageKeys,
                consumeTime,
                "订单超时自动关闭成功"
        );
    }

    private void deferDelivery(OrderTimeoutTask task) {
        try {
            int updated = outboxEventMapper.deferTimeoutDelivery(
                    task.getOutboxEventId(), task.getId(), task.getTimeoutTime());
            if (updated != 1) {
                throw new IllegalStateException("超时任务没有可重新投递的关联事件");
            }
        } catch (RuntimeException failure) {
            throw new DeferralUnavailable(task.getId(), failure);
        }
    }

    private static final class DeferralUnavailable extends RuntimeException {
        DeferralUnavailable(Long taskId, RuntimeException cause) {
            super("无法持久化超时任务的到期投递安排，taskId=" + taskId, cause);
        }
    }

    private static final class ConsumptionFailure extends RuntimeException {
        private final RuntimeException failure;
        ConsumptionFailure(RuntimeException failure) {
            super(failure);
            this.failure = failure;
        }
    }

    private OrderTimeoutTask acquireTaskProcessing(
            OrderTimeoutTask task) {

        Integer currentStatus =
                task.getTaskStatus();

        if (OrderTimeoutTaskStatusEnum.PROCESSING
                .getCode()
                .equals(currentStatus)) {

            return task;
        }

        boolean canAcquire =
                OrderTimeoutTaskStatusEnum.WAITING
                        .getCode()
                        .equals(currentStatus)
                        || OrderTimeoutTaskStatusEnum.FAILED
                        .getCode()
                        .equals(currentStatus);

        if (!canAcquire) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_TIMEOUT_TASK_STATUS_NOT_ALLOWED,
                    "当前超时任务状态不允许消费"
            );
        }

        Integer oldVersion =
                task.getVersion() == null
                        ? 0
                        : task.getVersion();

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
                oldVersion
        );

        wrapper.in(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.WAITING.getCode(),
                OrderTimeoutTaskStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getTaskStatus,
                OrderTimeoutTaskStatusEnum.PROCESSING.getCode()
        );

        wrapper.set(
                OrderTimeoutTask::getProcessTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getProcessResult,
                "RocketMQ消费者已抢占任务，开始处理"
        );

        wrapper.set(
                OrderTimeoutTask::getFailReason,
                null
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateUser,
                SYSTEM_OPERATOR_ID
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
                    "超时任务已被其他消费者处理"
            );
        }

        return orderTimeoutTaskMapper
                .selectByIdForUpdate(
                        task.getId()
                );
    }

    private void markTaskSuccess(
            OrderTimeoutTask task,
            String result) {

        updateTaskFinishedStatus(
                task,
                OrderTimeoutTaskStatusEnum.SUCCESS.getCode(),
                result,
                null,
                null
        );
    }

    private void markTaskSkipped(
            OrderTimeoutTask task,
            String result) {

        updateTaskFinishedStatus(
                task,
                OrderTimeoutTaskStatusEnum.SKIPPED.getCode(),
                result,
                null,
                null
        );
    }

    private void updateTaskFinishedStatus(
            OrderTimeoutTask task,
            Integer targetStatus,
            String processResult,
            String failReason,
            LocalDateTime nextRetryTime) {

        LocalDateTime now =
                LocalDateTime.now();

        OrderTimeoutTask latest =
                orderTimeoutTaskMapper.selectByIdForUpdate(
                        task.getId()
                );

        Integer oldVersion =
                latest.getVersion() == null
                        ? 0
                        : latest.getVersion();

        LambdaUpdateWrapper<OrderTimeoutTask> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OrderTimeoutTask::getId,
                latest.getId()
        );

        wrapper.eq(
                OrderTimeoutTask::getVersion,
                oldVersion
        );

        wrapper.set(
                OrderTimeoutTask::getTaskStatus,
                targetStatus
        );

        wrapper.set(
                OrderTimeoutTask::getProcessTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getProcessResult,
                processResult
        );

        wrapper.set(
                OrderTimeoutTask::getFailReason,
                truncate(
                        failReason,
                        MAX_FAIL_REASON_LENGTH
                )
        );

        wrapper.set(
                OrderTimeoutTask::getNextRetryTime,
                nextRetryTime
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateUser,
                SYSTEM_OPERATOR_ID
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
                    "超时任务状态更新失败"
            );
        }
    }

    private void saveSystemCloseStatusLog(
            CampusOrder order,
            String reason) {

        LocalDateTime now =
                LocalDateTime.now();

        OrderStatusLog log =
                new OrderStatusLog();

        log.setSchoolId(order.getSchoolId());
        log.setCampusId(order.getCampusId());
        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());

        log.setFromStatus(
                OrderStatusEnum.WAIT_PAY.getCode()
        );

        log.setToStatus(
                OrderStatusEnum.CLOSED.getCode()
        );

        log.setEventType(
                ORDER_EVENT_TYPE_CLOSE
        );

        log.setOperatorType(
                OPERATOR_TYPE_SYSTEM
        );

        log.setOperatorId(
                SYSTEM_OPERATOR_ID
        );

        log.setOperationDesc(
                "系统自动关闭超时未支付订单"
        );

        log.setReason(reason);

        log.setCreateTime(now);
        log.setUpdateTime(now);
        log.setCreateUser(SYSTEM_OPERATOR_ID);
        log.setUpdateUser(SYSTEM_OPERATOR_ID);
        log.setDeleted(0L);

        int rows =
                orderStatusLogMapper.insert(log);

        if (rows != 1 || log.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单关闭状态日志保存失败"
            );
        }
    }

    private boolean canAutoClose(
            CampusOrder order) {

        return OrderStatusEnum.WAIT_PAY
                .getCode()
                .equals(order.getOrderStatus())
                && PAY_STATUS_UNPAID
                .equals(order.getPayStatus())
                && FUND_STATUS_UNFROZEN
                .equals(order.getFundStatus())
                && order.getRunnerId() == null;
    }

    private OrderTimeoutTask getRequiredTaskForUpdate(
            Long taskId) {

        if (taskId == null || taskId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "超时任务ID不合法"
            );
        }

        OrderTimeoutTask task =
                orderTimeoutTaskMapper.selectByIdForUpdate(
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

    private void validateMessage(
            MessageExt messageExt,
            OrderTimeoutMessage message,
            String consumeKey) {

        if (messageExt == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "RocketMQ消息不能为空"
            );
        }

        if (message == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单超时消息体不能为空"
            );
        }

        if (message.getTaskId() == null
                || message.getTaskId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单超时消息taskId不合法"
            );
        }

        if (!StringUtils.hasText(consumeKey)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "消费幂等键不能为空"
            );
        }
    }

    private String parseBody(
            MessageExt messageExt) {

        if (messageExt == null
                || messageExt.getBody() == null) {

            return null;
        }

        return new String(
                messageExt.getBody(),
                StandardCharsets.UTF_8
        );
    }

    private OrderTimeoutMessage parseMessageBody(
            String body) {

        if (!StringUtils.hasText(body)) {
            return null;
        }

        try {
            return objectMapper.readValue(
                    body,
                    OrderTimeoutMessage.class
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单超时消息体JSON解析失败"
            );
        }
    }

    private String buildConsumeKey(
            String topic,
            String messageKeys,
            String messageId,
            OrderTimeoutMessage message) {

        String keyPart;

        if (StringUtils.hasText(messageKeys)) {
            keyPart = messageKeys;
        } else if (message != null
                && message.getTaskId() != null) {
            keyPart = "TASK:" + message.getTaskId();
        } else {
            keyPart = messageId;
        }

        return properties.getConsumerGroup()
                + ":"
                + defaultString(topic)
                + ":"
                + defaultString(keyPart);
    }

    private OrderTimeoutConsumeResultVO buildResult(
            Boolean success,
            Boolean skipped,
            Boolean orderClosed,
            OrderTimeoutTask task,
            CampusOrder order,
            String consumeKey,
            String messageId,
            String messageKeys,
            LocalDateTime consumeTime,
            String message) {

        return OrderTimeoutConsumeResultVO.builder()
                .success(success)
                .skipped(skipped)
                .orderClosed(orderClosed)
                .taskId(task == null ? null : task.getId())
                .taskNo(task == null ? null : task.getTaskNo())
                .orderId(task == null ? null : task.getOrderId())
                .orderNo(task == null ? null : task.getOrderNo())
                .taskStatus(task == null ? null : task.getTaskStatus())
                .taskStatusText(
                        task == null
                                ? null
                                : OrderTimeoutTaskStatusEnum
                                .getDesc(task.getTaskStatus())
                )
                .orderStatus(order == null ? null : order.getOrderStatus())
                .orderStatusText(
                        order == null
                                ? null
                                : getOrderStatusText(
                                order.getOrderStatus()
                        )
                )
                .consumeKey(consumeKey)
                .messageId(messageId)
                .messageKeys(messageKeys)
                .consumeTime(consumeTime)
                .message(message)
                .build();
    }

    private String getOrderStatusText(
            Integer orderStatus) {

        if (orderStatus == null) {
            return "";
        }

        for (OrderStatusEnum item : OrderStatusEnum.values()) {
            if (item.getCode().equals(orderStatus)) {
                return item.getDesc();
            }
        }

        return "";
    }

    /**
     * 记录失败信息。
     *
     * 注意：
     * 这里单独开启事务，避免正常消费事务回滚后失败状态也丢失。
     */
    private void recordFailureSafely(
            OrderTimeoutMessage message,
            String topic,
            String tag,
            String messageId,
            String messageKeys,
            String consumeKey,
            Exception exception) {

        try {
            transactionTemplate.executeWithoutResult(status -> {

                // 与正常消费相同，先锁任务再写消费记录。
                if (message != null && message.getTaskId() != null) {
                    markTaskFailedForRetry(message.getTaskId(), exception.getMessage());
                }

                mqConsumeRecordMapper.tryInsertProcessing(
                        properties.getConsumerGroup(),
                        topic,
                        tag,
                        messageId,
                        messageKeys,
                        consumeKey,
                        BIZ_TYPE_ORDER_TIMEOUT_TASK,
                        message == null ? null : message.getTaskId(),
                        message == null ? null : message.getTaskNo()
                );

                mqConsumeRecordMapper.markFailed(
                        consumeKey,
                        truncate(
                                exception.getMessage(),
                                MAX_FAIL_REASON_LENGTH
                        )
                );

            });
        } catch (Exception recordException) {
            log.error(
                    "记录订单超时消费失败信息异常，consumeKey={}",
                    consumeKey,
                    recordException
            );
        }
    }

    private void markTaskFailedForRetry(
            Long taskId,
            String failReason) {

        OrderTimeoutTask task =
                orderTimeoutTaskMapper.selectByIdForUpdate(
                        taskId
                );

        if (task == null
                || isDeleted(task.getDeleted())
                || OrderTimeoutTaskStatusEnum.isFinished(
                task.getTaskStatus())) {

            return;
        }

        int retryCount =
                task.getRetryCount() == null
                        ? 0
                        : task.getRetryCount();

        int maxRetryCount =
                task.getMaxRetryCount() == null
                        ? properties.getMaxTaskRetryCount()
                        : task.getMaxRetryCount();

        int nextRetryCount =
                retryCount + 1;

        boolean deadLetter =
                nextRetryCount >= maxRetryCount;

        Integer nextStatus =
                deadLetter
                        ? OrderTimeoutTaskStatusEnum.DEAD_LETTER.getCode()
                        : OrderTimeoutTaskStatusEnum.FAILED.getCode();

        LocalDateTime nextRetryTime =
                deadLetter
                        ? null
                        : LocalDateTime.now()
                        .plusSeconds(
                                properties
                                        .getPublishRetryIntervalSeconds()
                        );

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
                task.getVersion() == null
                        ? 0
                        : task.getVersion()
        );

        wrapper.set(
                OrderTimeoutTask::getTaskStatus,
                nextStatus
        );

        wrapper.set(
                OrderTimeoutTask::getRetryCount,
                nextRetryCount
        );

        wrapper.set(
                OrderTimeoutTask::getProcessTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getProcessResult,
                "订单超时任务处理失败"
        );

        wrapper.set(
                OrderTimeoutTask::getFailReason,
                truncate(
                        failReason,
                        MAX_FAIL_REASON_LENGTH
                )
        );

        wrapper.set(
                OrderTimeoutTask::getNextRetryTime,
                nextRetryTime
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateTime,
                now
        );

        wrapper.set(
                OrderTimeoutTask::getUpdateUser,
                SYSTEM_OPERATOR_ID
        );

        wrapper.setSql(
                "version = version + 1"
        );

        orderTimeoutTaskMapper.update(
                null,
                wrapper
        );
    }

    private void createFailureAlertSafely(
            OrderTimeoutMessage message,
            Exception exception) {

        if (message == null
                || message.getTaskId() == null) {
            return;
        }

        try {
            BusinessAlertCreateCommand command =
                    new BusinessAlertCreateCommand();

            command.setSchoolId(1L);
            command.setCampusId(1L);

            command.setAlertKey(
                    "ORDER_TIMEOUT_CONSUME_FAILED:TASK:"
                            + message.getTaskId()
            );

            command.setAlertTitle(
                    "订单超时任务消费失败"
            );

            command.setAlertContent(
                    "订单超时任务消费失败，taskId="
                            + message.getTaskId()
                            + "，orderNo="
                            + defaultString(message.getOrderNo())
                            + "，原因："
                            + truncate(
                            exception.getMessage(),
                            300
                    )
            );

            command.setAlertType(
                    AlertTypeEnum.ORDER_TIMEOUT.getCode()
            );

            command.setAlertLevel(
                    AlertLevelEnum.SERIOUS.getCode()
            );

            command.setBizType(
                    BIZ_TYPE_ORDER_TIMEOUT_TASK
            );

            command.setBizId(
                    message.getTaskId()
            );

            command.setBizNo(
                    message.getTaskNo()
            );

            command.setSourceModule(
                    ALERT_SOURCE_MODULE
            );

            command.setTriggerRule(
                    "RocketMQ订单超时消息消费失败"
            );

            command.setOperatorId(
                    SYSTEM_OPERATOR_ID
            );

            command.setReopenResolved(true);

            businessAlertCreateService
                    .createOrMergeAlert(command);

        } catch (Exception alertException) {
            log.error(
                    "创建订单超时消费失败告警异常，taskId={}",
                    message.getTaskId(),
                    alertException
            );
        }
    }

    private void createTimeoutAlert(
            OrderTimeoutTask task,
            String reason) {

        BusinessAlertCreateCommand command =
                new BusinessAlertCreateCommand();

        command.setSchoolId(task.getSchoolId());
        command.setCampusId(task.getCampusId());

        command.setAlertKey(
                "ORDER_TIMEOUT:TASK:"
                        + task.getId()
        );

        command.setAlertTitle(
                "订单超时提醒"
        );

        command.setAlertContent(
                "订单 "
                        + task.getOrderNo()
                        + " 已触发超时规则："
                        + reason
        );

        command.setAlertType(
                AlertTypeEnum.ORDER_TIMEOUT.getCode()
        );

        command.setAlertLevel(
                AlertLevelEnum.NORMAL.getCode()
        );

        command.setBizType(
                BIZ_TYPE_ORDER_TIMEOUT_TASK
        );

        command.setBizId(
                task.getId()
        );

        command.setBizNo(
                task.getTaskNo()
        );

        command.setSourceModule(
                ALERT_SOURCE_MODULE
        );

        command.setTriggerRule(
                "订单超时任务触发"
        );

        command.setOperatorId(
                SYSTEM_OPERATOR_ID
        );

        command.setReopenResolved(false);

        businessAlertCreateService
                .createOrMergeAlert(command);
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private String truncate(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength);
    }
}
