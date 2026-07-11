package com.campus.runner.modules.eta.outbox;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.config.EtaProperties;
import com.campus.runner.modules.eta.dto.EtaBacktestStartDTO;
import com.campus.runner.modules.eta.entity.EtaBacktestJob;
import com.campus.runner.modules.eta.mq.message.EtaBacktestStartMessage;
import com.campus.runner.modules.eta.mq.message.EtaOrderRecalculateMessage;
import com.campus.runner.modules.eta.outbox.support.EtaOutboxNoGenerator;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.mapper.OutboxEventMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * ETA Outbox 事件写入器。
 *
 * 注意：
 * 这里复用你项目已有的 timeout 模块里的 OutboxEvent / OutboxEventMapper。
 *
 * 虽然包名叫 timeout，但它映射的是通用 outbox_event 表。
 *
 * 工作方式：
 * 1. ETA 业务事务里先写业务表，例如 eta_backtest_job。
 * 2. 同一个事务里写 outbox_event。
 * 3. 你已有的 OutboxPublishScheduler 扫描 outbox_event。
 * 4. 扫描器根据 mq_topic、mq_tag、event_payload 投递 RocketMQ。
 */
@Component
@RequiredArgsConstructor
public class EtaOutboxEventWriter {

    private static final Long NOT_DELETED = 0L;

    /**
     * 0 待发布。
     *
     * 对应 OutboxEventStatusEnum.WAITING。
     */
    private static final Integer EVENT_STATUS_WAITING = 0;

    private static final Integer DEFAULT_MAX_RETRY_COUNT = 5;

    private static final String EVENT_TYPE_ETA_BACKTEST_START =
            "ETA_BACKTEST_START";

    private static final String EVENT_TYPE_ETA_ORDER_RECALCULATE =
            "ETA_ORDER_RECALCULATE";

    private static final String AGGREGATE_TYPE_ETA_BACKTEST_JOB =
            "ETA_BACKTEST_JOB";

    private static final String AGGREGATE_TYPE_ORDER =
            "ORDER";

    private final OutboxEventMapper outboxEventMapper;

    private final EtaProperties etaProperties;

    private final ObjectMapper objectMapper;

    /**
     * 保存 ETA 回测启动事件。
     *
     * 使用场景：
     * POST /admin-api/v1/eta/backtests
     *
     * 这个方法必须在业务事务内调用。
     */
    public void saveBacktestStartEvent(
            EtaBacktestJob job,
            EtaBacktestStartDTO startDTO,
            Long adminId) {

        validateBacktestJob(job);
        validateBacktestStartDTO(startDTO);

        EtaBacktestStartMessage message =
                new EtaBacktestStartMessage();

        message.setJobId(job.getId());
        message.setJobNo(job.getJobNo());
        message.setRequestId(job.getRequestId());
        message.setAdminId(adminId);
        message.setSchoolId(job.getSchoolId());
        message.setCampusId(job.getCampusId());
        message.setModelVersion(job.getModelVersion());
        message.setStartTime(job.getStartTime());
        message.setEndTime(job.getEndTime());
        message.setSampleLimit(startDTO.getSampleLimit());

        OutboxEvent event =
                new OutboxEvent();

        event.setSchoolId(job.getSchoolId());
        event.setCampusId(job.getCampusId());

        event.setEventNo(
                EtaOutboxNoGenerator.eventNo()
        );

        /*
         * 一个回测任务只允许生成一条启动事件。
         * 数据库 uk_event_key_deleted 会防重复。
         */
        event.setEventKey(
                EVENT_TYPE_ETA_BACKTEST_START
                        + ":"
                        + job.getId()
        );

        event.setEventType(
                EVENT_TYPE_ETA_BACKTEST_START
        );

        event.setAggregateType(
                AGGREGATE_TYPE_ETA_BACKTEST_JOB
        );

        event.setAggregateId(
                job.getId()
        );

        event.setAggregateNo(
                job.getJobNo()
        );

        event.setMqTopic(
                etaProperties
                        .getMq()
                        .getBacktestTopic()
        );

        event.setMqTag(
                etaProperties
                        .getMq()
                        .getBacktestTag()
        );

        event.setMqKeys(
                job.getJobNo()
        );

        event.setEventPayload(
                toJson(message)
        );

        event.setEventStatus(
                EVENT_STATUS_WAITING
        );

        /*
         * 关键点：
         * 你的 DelayMessagePublisher 要求 scheduledTime 不能为空。
         *
         * ETA 回测不需要延迟，所以设置为当前时间，
         * 表示扫描器扫描到后立即投递。
         */
        event.setScheduledTime(
                LocalDateTime.now()
        );

        event.setPublishedTime(null);
        event.setRetryCount(0);
        event.setMaxRetryCount(
                DEFAULT_MAX_RETRY_COUNT
        );

        /*
         * 设置为当前时间，满足扫描条件：
         * next_retry_time <= now。
         */
        event.setNextRetryTime(
                LocalDateTime.now()
        );

        event.setRocketmqMessageId(null);
        event.setFailReason(null);
        event.setVersion(0);

        event.setCreateUser(
                adminId == null ? 0L : adminId
        );

        event.setUpdateUser(
                adminId == null ? 0L : adminId
        );

        event.setDeleted(NOT_DELETED);

        insertOutboxEvent(event);
    }

    /**
     * 保存订单 ETA 重算事件。
     *
     * 使用场景：
     * 1. 订单创建后。
     * 2. 跑腿员接单后。
     * 3. 跑腿员取件后。
     * 4. 跑腿员位置变化超过阈值后。
     */
    public void saveOrderRecalculateEvent(
            Long schoolId,
            Long campusId,
            Long orderId,
            String orderNo,
            String triggerType,
            Long operatorId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算订单ID不能为空"
            );
        }

        if (!StringUtils.hasText(triggerType)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算触发类型不能为空"
            );
        }

        String eventNo =
                EtaOutboxNoGenerator.eventNo();

        EtaOrderRecalculateMessage message =
                new EtaOrderRecalculateMessage();

        message.setEventId(eventNo);
        message.setOrderId(orderId);
        message.setTriggerType(triggerType);
        message.setOperatorId(operatorId);

        OutboxEvent event =
                new OutboxEvent();

        event.setSchoolId(
                schoolId == null ? 1L : schoolId
        );

        event.setCampusId(
                campusId == null ? 1L : campusId
        );

        event.setEventNo(eventNo);

        /*
         * 同一个订单可以多次重算 ETA。
         * 所以 eventKey 使用 eventNo 保证唯一。
         */
        event.setEventKey(
                EVENT_TYPE_ETA_ORDER_RECALCULATE
                        + ":"
                        + eventNo
        );

        event.setEventType(
                EVENT_TYPE_ETA_ORDER_RECALCULATE
        );

        event.setAggregateType(
                AGGREGATE_TYPE_ORDER
        );

        event.setAggregateId(orderId);
        event.setAggregateNo(orderNo);

        event.setMqTopic(
                etaProperties
                        .getMq()
                        .getRecalculateTopic()
        );

        event.setMqTag(
                etaProperties
                        .getMq()
                        .getRecalculateTag()
        );

        event.setMqKeys(
                String.valueOf(orderId)
        );

        event.setEventPayload(
                toJson(message)
        );

        event.setEventStatus(
                EVENT_STATUS_WAITING
        );

        /*
         * 立即投递，但 scheduledTime 不能为空。
         */
        event.setScheduledTime(
                LocalDateTime.now()
        );

        event.setPublishedTime(null);
        event.setRetryCount(0);
        event.setMaxRetryCount(
                DEFAULT_MAX_RETRY_COUNT
        );
        event.setNextRetryTime(
                LocalDateTime.now()
        );

        event.setRocketmqMessageId(null);
        event.setFailReason(null);
        event.setVersion(0);

        event.setCreateUser(
                operatorId == null ? 0L : operatorId
        );

        event.setUpdateUser(
                operatorId == null ? 0L : operatorId
        );

        event.setDeleted(NOT_DELETED);

        insertOutboxEvent(event);
    }

    private void insertOutboxEvent(
            OutboxEvent event) {

        try {
            int rows =
                    outboxEventMapper.insert(event);

            if (rows != 1 || event.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "ETA Outbox事件保存失败"
                );
            }

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "ETA Outbox事件已存在，请勿重复提交"
            );
        }
    }

    private void validateBacktestJob(
            EtaBacktestJob job) {

        if (job == null
                || job.getId() == null
                || !StringUtils.hasText(job.getJobNo())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA回测任务信息不能为空"
            );
        }
    }

    private void validateBacktestStartDTO(
            EtaBacktestStartDTO startDTO) {

        if (startDTO == null
                || !StringUtils.hasText(startDTO.getRequestId())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA回测请求不能为空"
            );
        }
    }

    private String toJson(
            Object value) {

        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "ETA Outbox事件序列化失败"
            );
        }
    }
}