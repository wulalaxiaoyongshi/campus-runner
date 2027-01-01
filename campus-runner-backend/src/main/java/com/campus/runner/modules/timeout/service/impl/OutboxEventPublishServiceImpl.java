package com.campus.runner.modules.timeout.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.enums.OutboxEventStatusEnum;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.campus.runner.modules.timeout.mq.DelayMessagePublisher;
import com.campus.runner.modules.timeout.mq.DelayMessageSendResult;
import com.campus.runner.modules.timeout.service.OutboxEventPublishService;
import com.campus.runner.modules.timeout.vo.OutboxPublishResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox 事件发布服务实现。
 *
 * 设计重点：
 * 1. 扫描待发布事件。
 * 2. 每条事件独立事务处理。
 * 3. 发送 RocketMQ 成功后标记已发布。
 * 4. 发送失败后记录失败原因并设置下次重试时间。
 * 5. 超过最大重试次数后转死信。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OutboxEventPublishServiceImpl
        implements OutboxEventPublishService {

    private static final Long NOT_DELETED = 0L;

    private static final int DEFAULT_LIMIT = 50;

    private static final int MAX_LIMIT = 500;

    private static final int MAX_FAIL_REASON_LENGTH = 1000;

    private final OutboxEventMapper outboxEventMapper;

    private final DelayMessagePublisher delayMessagePublisher;

    private final OrderTimeoutRocketMqProperties properties;

    private final TransactionTemplate transactionTemplate;

    @Override
    public int publishDueEvents(int limit) {

        int safeLimit = normalizeLimit(limit);

        LocalDateTime now =
                LocalDateTime.now();

        LambdaQueryWrapper<OutboxEvent> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.in(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.WAITING.getCode(),
                OutboxEventStatusEnum.FAILED.getCode()
        );

        wrapper.and(item -> item
                .isNull(OutboxEvent::getNextRetryTime)
                .or()
                .le(OutboxEvent::getNextRetryTime, now)
        );

        wrapper.orderByAsc(
                OutboxEvent::getCreateTime
        );

        wrapper.orderByAsc(
                OutboxEvent::getId
        );

        Page<OutboxEvent> page = outboxEventMapper.selectPage(
                        new Page<>(1, safeLimit),
                        wrapper
                );

        List<Long> eventIds =
                page.getRecords()
                        .stream()
                        .map(OutboxEvent::getId)
                        .toList();

        int handledCount = 0;

        for (Long eventId : eventIds) {
            try {
                transactionTemplate.executeWithoutResult(status ->
                        publishOneInTransaction(eventId, true)
                );

                handledCount++;

            } catch (Exception exception) {
                log.error(
                        "Outbox事件发布异常，eventId={}",
                        eventId,
                        exception
                );
            }
        }

        return handledCount;
    }

    @Override
    public OutboxPublishResultVO publishOne(
            Long eventId) {

        return transactionTemplate.execute(status ->
                publishOneInTransaction(eventId, false)
        );
    }

    private OutboxPublishResultVO publishOneInTransaction(
            Long eventId, boolean fromScan) {

        OutboxEvent event = getRequiredEventForUpdate(eventId);

        // A consumer or another publisher may have rescheduled this candidate since the scan.
        if (fromScan && event.getNextRetryTime() != null
                && event.getNextRetryTime().isAfter(LocalDateTime.now())) {
            return toPublishResult(event, "事件尚未到达下次投递时间");
        }

        if (OutboxEventStatusEnum.PUBLISHED
                .getCode()
                .equals(event.getEventStatus())) {

            return toPublishResult(
                    event,
                    "Outbox事件已发布，无需重复发布"
            );
        }

        if (OutboxEventStatusEnum.CANCELLED
                .getCode()
                .equals(event.getEventStatus())) {

            return toPublishResult(
                    event,
                    "Outbox事件已取消，无需发布"
            );
        }

        if (OutboxEventStatusEnum.DEAD_LETTER
                .getCode()
                .equals(event.getEventStatus())) {

            return toPublishResult(
                    event,
                    "Outbox事件已进入死信，不再自动发布"
            );
        }

        boolean publishable =
                OutboxEventStatusEnum.WAITING
                        .getCode()
                        .equals(event.getEventStatus())
                        || OutboxEventStatusEnum.FAILED
                        .getCode()
                        .equals(event.getEventStatus());

        if (!publishable) {
            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_STATUS_NOT_ALLOWED,
                    "当前Outbox事件状态不允许发布"
            );
        }

        try {
            DelayMessageSendResult sendResult =
                    delayMessagePublisher.sendDeliverTimeMessage(
                            event.getMqTopic(),
                            event.getMqTag(),
                            event.getMqKeys(),
                            event.getEventPayload(),
                            event.getScheduledTime()
                    );

            requirePublishConfirmation(sendResult);
            markPublished(event, sendResult);

            OutboxEvent updated = outboxEventMapper.selectById(event.getId());

            return toPublishResult(
                    updated,
                    "Outbox事件发布成功"
            );

        } catch (Exception exception) {

            markPublishFailed(
                    event,
                    StringUtils.hasText(exception.getMessage())
                            ? exception.getMessage() : exception.getClass().getSimpleName()
            );

            OutboxEvent updated =
                    outboxEventMapper.selectById(
                            event.getId()
                    );

            return toPublishResult(
                    updated,
                    "Outbox事件发布失败，等待重试"
            );
        }
    }

    private void requirePublishConfirmation(DelayMessageSendResult result) {
        if (result == null) {
            throw new IllegalStateException("RocketMQ returned no SendResult");
        }
        String status = result.getSendStatus();
        String messageId = result.getMessageId();
        // The confirmation column is VARCHAR(128). Keep uncertain receipts in fail_reason.
        if (!SendStatus.SEND_OK.name().equals(status)
                || !StringUtils.hasText(messageId) || messageId.length() > 128) {
            throw new IllegalStateException("RocketMQ publish unconfirmed: sendStatus="
                    + truncate(status, 64) + ", messageId=" + truncate(messageId, 128));
        }
    }

    private OutboxEvent getRequiredEventForUpdate(
            Long eventId) {

        if (eventId == null || eventId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "Outbox事件ID不合法"
            );
        }

        OutboxEvent event =
                outboxEventMapper.selectByIdForUpdate(
                        eventId
                );

        if (event == null
                || isDeleted(event.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_NOT_FOUND,
                    "Outbox事件不存在"
            );
        }

        return event;
    }

    private void markPublished(
            OutboxEvent event,
            DelayMessageSendResult sendResult) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<OutboxEvent> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OutboxEvent::getId,
                event.getId()
        );

        wrapper.eq(
                OutboxEvent::getVersion,
                safeVersion(event.getVersion())
        );

        wrapper.in(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.WAITING.getCode(),
                OutboxEventStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.PUBLISHED.getCode()
        );

        wrapper.set(
                OutboxEvent::getPublishedTime,
                now
        );

        wrapper.set(
                OutboxEvent::getRocketmqMessageId,
                sendResult.getMessageId()
        );

        wrapper.set(
                OutboxEvent::getFailReason,
                null
        );

        wrapper.set(
                OutboxEvent::getUpdateTime,
                now
        );

        wrapper.set(
                OutboxEvent::getUpdateUser,
                0L
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                outboxEventMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_STATUS_NOT_ALLOWED,
                    "Outbox事件状态已变化，发布成功但状态更新失败，请人工核查"
            );
        }
    }

    private void markPublishFailed(
            OutboxEvent event,
            String failReason) {

        LocalDateTime now =
                LocalDateTime.now();

        int retryCount =
                event.getRetryCount() == null
                        ? 0
                        : event.getRetryCount();

        int maxRetryCount =
                event.getMaxRetryCount() == null
                        ? properties.getMaxPublishRetryCount()
                        : event.getMaxRetryCount();

        int nextRetryCount =
                retryCount + 1;

        boolean deadLetter =
                nextRetryCount >= maxRetryCount;

        Integer nextStatus =
                deadLetter
                        ? OutboxEventStatusEnum.DEAD_LETTER.getCode()
                        : OutboxEventStatusEnum.FAILED.getCode();

        LocalDateTime nextRetryTime =
                deadLetter
                        ? null
                        : now.plusSeconds(
                        properties.getPublishRetryIntervalSeconds()
                );

        LambdaUpdateWrapper<OutboxEvent> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                OutboxEvent::getId,
                event.getId()
        );

        wrapper.eq(
                OutboxEvent::getVersion,
                safeVersion(event.getVersion())
        );

        wrapper.in(
                OutboxEvent::getEventStatus,
                OutboxEventStatusEnum.WAITING.getCode(),
                OutboxEventStatusEnum.FAILED.getCode()
        );

        wrapper.set(
                OutboxEvent::getEventStatus,
                nextStatus
        );

        wrapper.set(
                OutboxEvent::getRetryCount,
                nextRetryCount
        );

        wrapper.set(
                OutboxEvent::getNextRetryTime,
                nextRetryTime
        );

        wrapper.set(
                OutboxEvent::getFailReason,
                truncate(
                        failReason,
                        MAX_FAIL_REASON_LENGTH
                )
        );

        wrapper.set(
                OutboxEvent::getUpdateTime,
                now
        );

        wrapper.set(
                OutboxEvent::getUpdateUser,
                0L
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                outboxEventMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_STATUS_NOT_ALLOWED,
                    "Outbox事件发布失败状态更新失败"
            );
        }
    }

    private OutboxPublishResultVO toPublishResult(
            OutboxEvent event,
            String message) {

        return OutboxPublishResultVO.builder()
                .eventId(event.getId())
                .eventNo(event.getEventNo())
                .eventKey(event.getEventKey())
                .eventStatus(event.getEventStatus())
                .eventStatusText(
                        OutboxEventStatusEnum.getDesc(
                                event.getEventStatus()
                        )
                )
                .rocketmqMessageId(
                        event.getRocketmqMessageId()
                )
                .retryCount(event.getRetryCount())
                .failReason(event.getFailReason())
                .publishedTime(event.getPublishedTime())
                .message(message)
                .build();
    }

    private int normalizeLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }

        return Math.min(limit, MAX_LIMIT);
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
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
