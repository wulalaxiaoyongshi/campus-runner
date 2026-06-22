package com.campus.runner.modules.timeout.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.timeout.dto.OrderTimeoutTaskCreateCommand;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OrderTimeoutRule;
import com.campus.runner.modules.timeout.entity.OrderTimeoutTask;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.enums.*;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutRuleMapper;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper;
import com.campus.runner.modules.timeout.mq.OrderTimeoutMessage;
import com.campus.runner.modules.timeout.service.OrderTimeoutTaskCreateService;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.campus.runner.modules.timeout.support.TimeoutNoGenerator;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskCreateResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 订单超时任务创建服务实现。
 *
 * 核心设计：
 * 1. 创建订单时不直接发 RocketMQ。
 * 2. 订单事务内只写 order_timeout_task 和 outbox_event。
 * 3. RocketMQ 发送由 OutboxPublishScheduler 异步扫描完成。
 *
 * 为什么这样设计：
 * 1. 如果订单保存成功，但 RocketMQ 发送失败，会出现订单无超时处理。
 * 2. 如果 RocketMQ 发送成功，但订单事务回滚，会出现不存在订单的超时消息。
 * 3. Outbox 可以把业务数据和消息发送拆开，实现最终一致。
 */
@Service
@RequiredArgsConstructor
public class OrderTimeoutTaskCreateServiceImpl
        implements OrderTimeoutTaskCreateService {

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Long NOT_DELETED = 0L;

    private static final String EVENT_KEY_PREFIX =
            "ORDER_TIMEOUT_TASK:";

    private static final String MQ_KEYS_PREFIX =
            "ORDER_TIMEOUT_TASK:";

    private final OrderTimeoutRuleMapper orderTimeoutRuleMapper;

    private final OrderTimeoutTaskMapper orderTimeoutTaskMapper;

    private final OutboxEventCreateService outboxEventCreateService;

    private final TimeoutNoGenerator timeoutNoGenerator;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public OrderTimeoutTaskCreateResultVO createWaitPayTimeoutTask(
            CampusOrder order,
            Long operatorId) {

        OrderTimeoutTaskCreateCommand command =
                new OrderTimeoutTaskCreateCommand();

        command.setOrder(order);
        command.setRuleCode(
                TimeoutRuleCodeConstant.WAIT_PAY_AUTO_CLOSE
        );
        command.setOperatorId(operatorId);

        return createTimeoutTask(command);
    }

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public OrderTimeoutTaskCreateResultVO createTimeoutTask(
            OrderTimeoutTaskCreateCommand command) {

        normalizeCommand(command);
        validateCommand(command);

        CampusOrder order =
                command.getOrder();

        OrderTimeoutRule rule =
                orderTimeoutRuleMapper
                        .selectEnabledByRuleCode(
                                command.getRuleCode()
                        );

        if (rule == null
                || isDeleted(rule.getDeleted())) {

            return skipped(
                    order,
                    command.getRuleCode(),
                    "订单超时规则不存在或未启用"
            );
        }

        /*
         * 创建待支付超时任务前，必须校验订单快照。
         *
         * 只有待支付、未支付、未冻结的订单才需要超时关闭。
         * 如果未来新增其他规则，可在这里扩展成不同规则处理器。
         */
        if (!isOrderMatchRule(order, rule)) {
            return skipped(
                    order,
                    command.getRuleCode(),
                    "订单当前状态不匹配超时规则"
            );
        }

        /*
         * 同一订单 + 同一规则只能有一个超时任务。
         *
         * 这里先加锁查询，避免重复创建。
         * 数据库唯一索引 uk_order_rule_deleted 继续兜底。
         */
        OrderTimeoutTask existing =
                orderTimeoutTaskMapper
                        .selectByOrderIdAndRuleCodeForUpdate(
                                order.getId(),
                                rule.getRuleCode()
                        );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existingResult(
                    existing,
                    "订单超时任务已存在，无需重复创建"
            );
        }

        try {
            return createNewTaskAndOutbox(
                    order,
                    rule,
                    command.getOperatorId()
            );
        } catch (DuplicateKeyException exception) {

            OrderTimeoutTask concurrentExisting =
                    orderTimeoutTaskMapper
                            .selectByOrderIdAndRuleCodeForUpdate(
                                    order.getId(),
                                    rule.getRuleCode()
                            );

            if (concurrentExisting == null
                    || isDeleted(
                    concurrentExisting.getDeleted())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单超时任务并发创建失败"
                );
            }

            return existingResult(
                    concurrentExisting,
                    "订单超时任务已被并发创建"
            );
        }
    }

    private OrderTimeoutTaskCreateResultVO createNewTaskAndOutbox(
            CampusOrder order,
            OrderTimeoutRule rule,
            Long operatorId) {

        LocalDateTime now =
                LocalDateTime.now();

        LocalDateTime baseTime =
                order.getCreateTime() == null
                        ? now
                        : order.getCreateTime();

        LocalDateTime timeoutTime =
                baseTime.plusMinutes(
                        rule.getTimeoutMinutes()
                );

        OrderTimeoutTask task =
                new OrderTimeoutTask();

        task.setSchoolId(order.getSchoolId());
        task.setCampusId(order.getCampusId());

        task.setTaskNo(
                timeoutNoGenerator.orderTimeoutTaskNo()
        );

        task.setRuleCode(rule.getRuleCode());

        task.setOrderId(order.getId());
        task.setOrderNo(order.getOrderNo());

        task.setUserId(order.getUserId());
        task.setRunnerId(order.getRunnerId());

        task.setOriginOrderStatus(
                order.getOrderStatus()
        );

        task.setOriginPayStatus(
                order.getPayStatus()
        );

        task.setOriginFundStatus(
                order.getFundStatus()
        );

        task.setTimeoutMinutes(
                rule.getTimeoutMinutes()
        );

        task.setTimeoutTime(timeoutTime);

        task.setTimeoutAction(
                rule.getTimeoutAction()
        );

        task.setTaskStatus(
                OrderTimeoutTaskStatusEnum
                        .WAITING
                        .getCode()
        );

        task.setProcessTime(null);
        task.setProcessResult(null);
        task.setFailReason(null);

        task.setRetryCount(0);
        task.setMaxRetryCount(
                rule.getMaxRetryCount()
        );
        task.setNextRetryTime(timeoutTime);

        task.setOutboxEventId(null);
        task.setRocketmqMessageId(null);
        task.setRocketmqTopic(rule.getMqTopic());
        task.setRocketmqTag(rule.getMqTag());

        task.setCancelUser(null);
        task.setCancelTime(null);
        task.setCancelReason(null);

        task.setVersion(0);

        task.setCreateTime(now);
        task.setUpdateTime(now);
        task.setCreateUser(operatorId);
        task.setUpdateUser(operatorId);
        task.setDeleted(0L);

        int taskRows =
                orderTimeoutTaskMapper.insert(task);

        if (taskRows != 1 || task.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单超时任务创建失败"
            );
        }

        /*
         * 构造 RocketMQ 消息体。
         *
         * 这里消息体只是一个“触发器快照”，
         * 消费端必须根据 taskId 回表查询最新任务和订单状态。
         */
        OrderTimeoutMessage message =
                OrderTimeoutMessage.builder()
                        .taskId(task.getId())
                        .taskNo(task.getTaskNo())
                        .ruleCode(task.getRuleCode())
                        .orderId(order.getId())
                        .orderNo(order.getOrderNo())
                        .userId(order.getUserId())
                        .timeoutTime(timeoutTime)
                        .timeoutAction(rule.getTimeoutAction())
                        .build();

        OutboxEventCreateCommand outboxCommand =
                new OutboxEventCreateCommand();

        outboxCommand.setSchoolId(task.getSchoolId());
        outboxCommand.setCampusId(task.getCampusId());

        outboxCommand.setEventKey(
                EVENT_KEY_PREFIX + task.getId()
        );

        outboxCommand.setEventType(
                OutboxEventTypeConstant
                        .ORDER_TIMEOUT_CREATED
        );

        outboxCommand.setAggregateType(
                OutboxAggregateTypeConstant
                        .ORDER_TIMEOUT_TASK
        );

        outboxCommand.setAggregateId(task.getId());
        outboxCommand.setAggregateNo(task.getTaskNo());

        outboxCommand.setMqTopic(rule.getMqTopic());
        outboxCommand.setMqTag(rule.getMqTag());

        outboxCommand.setMqKeys(
                MQ_KEYS_PREFIX
                        + task.getId()
                        + ":ORDER:"
                        + order.getId()
        );

        outboxCommand.setPayload(message);

        outboxCommand.setScheduledTime(timeoutTime);
        outboxCommand.setMaxRetryCount(
                rule.getMaxRetryCount()
        );
        outboxCommand.setOperatorId(operatorId);

        OutboxEvent outboxEvent =
                outboxEventCreateService
                        .createOrGetEvent(
                                outboxCommand
                        );

        bindOutboxEventToTask(
                task,
                outboxEvent,
                operatorId
        );

        OrderTimeoutTask updatedTask =
                orderTimeoutTaskMapper.selectById(
                        task.getId()
                );

        return OrderTimeoutTaskCreateResultVO.builder()
                .taskId(updatedTask.getId())
                .taskNo(updatedTask.getTaskNo())
                .orderId(updatedTask.getOrderId())
                .orderNo(updatedTask.getOrderNo())
                .ruleCode(updatedTask.getRuleCode())
                .timeoutTime(updatedTask.getTimeoutTime())
                .taskStatus(updatedTask.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum
                                .getDesc(
                                        updatedTask.getTaskStatus()
                                )
                )
                .outboxEventId(outboxEvent.getId())
                .outboxEventNo(outboxEvent.getEventNo())
                .created(true)
                .skipped(false)
                .skipReason(null)
                .message("订单超时任务创建成功")
                .build();
    }

    private void bindOutboxEventToTask(
            OrderTimeoutTask task,
            OutboxEvent outboxEvent,
            Long operatorId) {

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
                OrderTimeoutTask::getOutboxEventId,
                outboxEvent.getId()
        );

        wrapper.set(
                OrderTimeoutTask::getRocketmqTopic,
                outboxEvent.getMqTopic()
        );

        wrapper.set(
                OrderTimeoutTask::getRocketmqTag,
                outboxEvent.getMqTag()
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
                    "订单超时任务绑定Outbox事件失败"
            );
        }
    }

    private boolean isOrderMatchRule(
            CampusOrder order,
            OrderTimeoutRule rule) {

        boolean orderStatusMatch =
                equalsCode(
                        order.getOrderStatus(),
                        rule.getTriggerOrderStatus()
                );

        boolean payStatusMatch =
                rule.getTriggerPayStatus() == null
                        || equalsCode(
                        order.getPayStatus(),
                        rule.getTriggerPayStatus()
                );

        boolean fundStatusMatch =
                rule.getTriggerFundStatus() == null
                        || equalsCode(
                        order.getFundStatus(),
                        rule.getTriggerFundStatus()
                );

        boolean actionValid =
                OrderTimeoutActionEnum.isValid(
                        rule.getTimeoutAction()
                );

        boolean ruleEnabled =
                OrderTimeoutRuleStatusEnum
                        .ENABLED
                        .getCode()
                        .equals(
                                rule.getRuleStatus()
                        );

        return orderStatusMatch
                && payStatusMatch
                && fundStatusMatch
                && actionValid
                && ruleEnabled;
    }

    private OrderTimeoutTaskCreateResultVO existingResult(
            OrderTimeoutTask task,
            String message) {

        return OrderTimeoutTaskCreateResultVO.builder()
                .taskId(task.getId())
                .taskNo(task.getTaskNo())
                .orderId(task.getOrderId())
                .orderNo(task.getOrderNo())
                .ruleCode(task.getRuleCode())
                .timeoutTime(task.getTimeoutTime())
                .taskStatus(task.getTaskStatus())
                .taskStatusText(
                        OrderTimeoutTaskStatusEnum
                                .getDesc(
                                        task.getTaskStatus()
                                )
                )
                .outboxEventId(task.getOutboxEventId())
                .outboxEventNo(null)
                .created(false)
                .skipped(false)
                .skipReason(null)
                .message(message)
                .build();
    }

    private OrderTimeoutTaskCreateResultVO skipped(
            CampusOrder order,
            String ruleCode,
            String reason) {

        return OrderTimeoutTaskCreateResultVO.builder()
                .taskId(null)
                .taskNo(null)
                .orderId(
                        order == null
                                ? null
                                : order.getId()
                )
                .orderNo(
                        order == null
                                ? null
                                : order.getOrderNo()
                )
                .ruleCode(ruleCode)
                .timeoutTime(null)
                .taskStatus(null)
                .taskStatusText(null)
                .outboxEventId(null)
                .outboxEventNo(null)
                .created(false)
                .skipped(true)
                .skipReason(reason)
                .message("订单超时任务已跳过：" + reason)
                .build();
    }

    private void normalizeCommand(
            OrderTimeoutTaskCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单超时任务创建命令不能为空"
            );
        }

        command.setRuleCode(
                trimToNull(
                        command.getRuleCode()
                )
        );

        if (!StringUtils.hasText(
                command.getRuleCode())) {

            command.setRuleCode(
                    TimeoutRuleCodeConstant
                            .WAIT_PAY_AUTO_CLOSE
            );
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(
                    SYSTEM_OPERATOR_ID
            );
        }
    }

    private void validateCommand(
            OrderTimeoutTaskCreateCommand command) {

        CampusOrder order =
                command.getOrder();

        if (order == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单不能为空"
            );
        }

        if (order.getId() == null
                || order.getId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        if (!StringUtils.hasText(
                order.getOrderNo())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单编号不能为空"
            );
        }

        if (order.getSchoolId() == null
                || order.getSchoolId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单学校ID不合法"
            );
        }

        if (order.getCampusId() == null
                || order.getCampusId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单校区ID不合法"
            );
        }

        if (order.getUserId() == null
                || order.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单用户ID不合法"
            );
        }

        /*
         * 当前 P02 只支持待支付订单超时自动关闭。
         *
         * 这里做显式限制，避免后续误调用导致错误任务。
         */
        if (!TimeoutRuleCodeConstant
                .WAIT_PAY_AUTO_CLOSE
                .equals(command.getRuleCode())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "暂不支持该订单超时规则"
            );
        }

        if (command.getOperatorId() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "操作人ID不合法"
            );
        }
    }

    private boolean equalsCode(
            Integer left,
            Integer right) {

        return left != null && left.equals(right);
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}