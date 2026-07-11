package com.campus.runner.modules.dispatch.outbox;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.config.DispatchProperties;
import com.campus.runner.modules.dispatch.entity.DispatchTask;
import com.campus.runner.modules.dispatch.mq.message.DispatchAutoStartMessage;
import com.campus.runner.modules.dispatch.support.DispatchNoGenerator;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.enums.OutboxEventStatusEnum;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * P08 智能派单 Outbox 事件写入器。
 *
 * 作用：
 * 1. 不直接发送 RocketMQ。
 * 2. 只负责把自动派单事件写入 outbox_event。
 * 3. 由你项目已有的通用 Outbox 扫描器可靠投递 MQ。
 */
@Component
@RequiredArgsConstructor
public class DispatchOutboxEventWriter {

    private static final Long NOT_DELETED = 0L;

    private static final String EVENT_TYPE_DISPATCH_AUTO_START =
            "DISPATCH_AUTO_START";

    private static final String AGGREGATE_TYPE_DISPATCH_TASK =
            "DISPATCH_TASK";

    private static final int DEFAULT_MAX_RETRY_COUNT = 5;

    private final OutboxEventMapper outboxEventMapper;

    private final DispatchProperties dispatchProperties;

    private final ObjectMapper objectMapper;

    /**
     * 保存自动派单启动事件。
     *
     * 必须在业务事务内调用。
     */
    public void saveAutoDispatchEvent(
            DispatchTask task,
            Long operatorId,
            String requestId) {

        if (task == null
                || task.getId() == null
                || task.getTaskNo() == null
                || task.getTaskNo().isBlank()) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "派单任务不能为空"
            );
        }

        String eventNo =
                DispatchNoGenerator.outboxEventNo();

        DispatchAutoStartMessage message =
                new DispatchAutoStartMessage();

        message.setEventId(eventNo);
        message.setTaskId(task.getId());
        message.setTaskNo(task.getTaskNo());
        message.setOrderId(task.getOrderId());
        message.setOrderNo(task.getOrderNo());
        message.setOperatorId(operatorId);
        message.setSchoolId(task.getSchoolId());
        message.setCampusId(task.getCampusId());
        message.setRequestId(requestId);
        message.setTriggerTime(LocalDateTime.now());

        OutboxEvent event =
                new OutboxEvent();

        event.setSchoolId(task.getSchoolId());
        event.setCampusId(task.getCampusId());
        event.setEventNo(eventNo);

        /*
         * eventKey 唯一。
         *
         * 同一个 task + requestId 只允许写一条自动派单 MQ 事件。
         */
        event.setEventKey(
                EVENT_TYPE_DISPATCH_AUTO_START
                        + ":"
                        + task.getId()
                        + ":"
                        + requestId
        );

        event.setEventType(EVENT_TYPE_DISPATCH_AUTO_START);
        event.setAggregateType(AGGREGATE_TYPE_DISPATCH_TASK);
        event.setAggregateId(task.getId());
        event.setAggregateNo(task.getTaskNo());

        event.setMqTopic(
                dispatchProperties
                        .getMq()
                        .getAutoDispatchTopic()
        );

        event.setMqTag(
                dispatchProperties
                        .getMq()
                        .getAutoDispatchTag()
        );

        event.setMqKeys(task.getTaskNo());
        event.setEventPayload(toJson(message));

        event.setEventStatus(
                OutboxEventStatusEnum
                        .WAITING
                        .getCode()
        );

        /*
         * 你项目的 DelayMessagePublisher 要求 scheduledTime 不能为空。
         * 自动派单不需要延迟，所以设置为当前时间，表示立即投递。
         */
        event.setScheduledTime(LocalDateTime.now());
        event.setPublishedTime(null);
        event.setRetryCount(0);
        event.setMaxRetryCount(DEFAULT_MAX_RETRY_COUNT);
        event.setNextRetryTime(LocalDateTime.now());
        event.setRocketmqMessageId(null);
        event.setFailReason(null);
        event.setVersion(0);
        event.setCreateUser(operatorId == null ? 0L : operatorId);
        event.setUpdateUser(operatorId == null ? 0L : operatorId);
        event.setDeleted(NOT_DELETED);

        try {
            int rows =
                    outboxEventMapper.insert(event);

            if (rows != 1 || event.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "自动派单Outbox事件保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "自动派单Outbox事件已存在，请勿重复提交"
            );
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "自动派单Outbox事件序列化失败"
            );
        }
    }
}