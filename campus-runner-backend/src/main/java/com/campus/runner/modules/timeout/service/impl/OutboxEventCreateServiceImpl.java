package com.campus.runner.modules.timeout.service.impl;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.enums.OutboxEventStatusEnum;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.campus.runner.modules.timeout.support.TimeoutNoGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * Outbox 事件创建服务实现。
 *
 * 重点：
 * 这里使用 Propagation.MANDATORY，表示必须在外层业务事务中调用。
 * 这样才能保证“业务数据”和“Outbox事件”一起提交或一起回滚。
 */
@Service
@RequiredArgsConstructor
public class OutboxEventCreateServiceImpl
        implements OutboxEventCreateService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final int MAX_EVENT_KEY_LENGTH = 128;

    private static final int MAX_EVENT_TYPE_LENGTH = 64;

    private static final int MAX_AGGREGATE_TYPE_LENGTH = 64;

    private static final int MAX_TOPIC_LENGTH = 128;

    private static final int MAX_TAG_LENGTH = 128;

    private static final int MAX_KEYS_LENGTH = 255;

    private final OutboxEventMapper outboxEventMapper;

    private final TimeoutNoGenerator timeoutNoGenerator;

    private final ObjectMapper objectMapper;

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public OutboxEvent createOrGetEvent(
            OutboxEventCreateCommand command) {

        normalizeCommand(command);
        validateCommand(command);

        OutboxEvent existing =
                outboxEventMapper
                        .selectByEventKeyForUpdate(
                                command.getEventKey()
                        );

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existing;
        }

        try {
            return createNewEvent(command);
        } catch (DuplicateKeyException exception) {

            OutboxEvent concurrentExisting =
                    outboxEventMapper
                            .selectByEventKeyForUpdate(
                                    command.getEventKey()
                            );

            if (concurrentExisting == null
                    || isDeleted(
                    concurrentExisting.getDeleted())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "Outbox事件并发创建失败"
                );
            }

            return concurrentExisting;
        }
    }

    private OutboxEvent createNewEvent(
            OutboxEventCreateCommand command) {

        LocalDateTime now =
                LocalDateTime.now();

        OutboxEvent event =
                new OutboxEvent();

        event.setSchoolId(command.getSchoolId());
        event.setCampusId(command.getCampusId());

        event.setEventNo(
                timeoutNoGenerator.outboxEventNo()
        );

        event.setEventKey(command.getEventKey());
        event.setEventType(command.getEventType());

        event.setAggregateType(command.getAggregateType());
        event.setAggregateId(command.getAggregateId());
        event.setAggregateNo(command.getAggregateNo());

        event.setMqTopic(command.getMqTopic());
        event.setMqTag(command.getMqTag());
        event.setMqKeys(command.getMqKeys());

        event.setEventPayload(
                serializePayload(command.getPayload())
        );

        event.setEventStatus(
                OutboxEventStatusEnum.WAITING.getCode()
        );

        event.setScheduledTime(command.getScheduledTime());
        event.setPublishedTime(null);

        event.setRetryCount(0);
        event.setMaxRetryCount(command.getMaxRetryCount());
        event.setNextRetryTime(now);

        event.setRocketmqMessageId(null);
        event.setFailReason(null);

        event.setVersion(0);

        event.setCreateTime(now);
        event.setUpdateTime(now);
        event.setCreateUser(command.getOperatorId());
        event.setUpdateUser(command.getOperatorId());
        event.setDeleted(0L);

        int rows =
                outboxEventMapper.insert(event);

        if (rows != 1 || event.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "Outbox事件创建失败"
            );
        }

        return event;
    }

    private void normalizeCommand(
            OutboxEventCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox事件创建命令不能为空"
            );
        }

        if (command.getSchoolId() == null) {
            command.setSchoolId(DEFAULT_SCHOOL_ID);
        }

        if (command.getCampusId() == null) {
            command.setCampusId(DEFAULT_CAMPUS_ID);
        }

        command.setEventKey(
                trimToNull(command.getEventKey())
        );

        command.setEventType(
                trimToNull(command.getEventType())
        );

        command.setAggregateType(
                trimToNull(command.getAggregateType())
        );

        command.setAggregateNo(
                trimToNull(command.getAggregateNo())
        );

        command.setMqTopic(
                trimToNull(command.getMqTopic())
        );

        command.setMqTag(
                trimToNull(command.getMqTag())
        );

        command.setMqKeys(
                trimToNull(command.getMqKeys())
        );

        if (command.getMaxRetryCount() == null) {
            command.setMaxRetryCount(5);
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(SYSTEM_OPERATOR_ID);
        }
    }

    private void validateCommand(
            OutboxEventCreateCommand command) {

        if (command.getSchoolId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox学校ID不合法"
            );
        }

        if (command.getCampusId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox校区ID不合法"
            );
        }

        validateText(
                command.getEventKey(),
                "事件幂等键不能为空",
                "事件幂等键长度不能超过128位",
                MAX_EVENT_KEY_LENGTH
        );

        validateText(
                command.getEventType(),
                "事件类型不能为空",
                "事件类型长度不能超过64位",
                MAX_EVENT_TYPE_LENGTH
        );

        validateText(
                command.getAggregateType(),
                "聚合类型不能为空",
                "聚合类型长度不能超过64位",
                MAX_AGGREGATE_TYPE_LENGTH
        );

        if (command.getAggregateId() == null
                || command.getAggregateId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "聚合ID不合法"
            );
        }

        validateText(
                command.getMqTopic(),
                "MQ Topic不能为空",
                "MQ Topic长度不能超过128位",
                MAX_TOPIC_LENGTH
        );

        if (StringUtils.hasText(command.getMqTag())
                && command.getMqTag().length() > MAX_TAG_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "MQ Tag长度不能超过128位"
            );
        }

        if (StringUtils.hasText(command.getMqKeys())
                && command.getMqKeys().length() > MAX_KEYS_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "MQ Keys长度不能超过255位"
            );
        }

        if (command.getPayload() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox消息体不能为空"
            );
        }

        if (command.getScheduledTime() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox计划投递时间不能为空"
            );
        }

        if (command.getMaxRetryCount() < 0
                || command.getMaxRetryCount() > 20) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox最大重试次数必须在0到20之间"
            );
        }

        if (command.getOperatorId() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "操作人ID不合法"
            );
        }
    }

    private void validateText(
            String value,
            String emptyMessage,
            String maxMessage,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    emptyMessage
            );
        }

        if (value.length() > maxLength) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    maxMessage
            );
        }
    }

    private String serializePayload(
            Object payload) {

        if (payload instanceof String stringPayload) {
            return stringPayload;
        }

        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "Outbox消息体序列化失败"
            );
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && deleted != 0L;
    }
}