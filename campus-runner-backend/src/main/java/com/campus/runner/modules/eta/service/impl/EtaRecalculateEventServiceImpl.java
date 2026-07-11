package com.campus.runner.modules.eta.service.impl;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.entity.EtaConfig;
import com.campus.runner.modules.eta.enums.EtaTriggerTypeEnum;
import com.campus.runner.modules.eta.mapper.EtaConfigMapper;
import com.campus.runner.modules.eta.outbox.EtaOutboxEventWriter;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
import com.campus.runner.modules.order.entity.CampusOrder;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * ETA 重算事件服务实现。
 *
 * 核心原则：
 * 1. 这里不直接计算 ETA。
 * 2. 这里只写 outbox_event。
 * 3. outbox_event 由通用 Outbox 扫描器投递 RocketMQ。
 * 4. RocketMQ 消费者 EtaOrderRecalculateConsumer 才真正计算 ETA。
 *
 * 为什么这样设计：
 * 订单状态流转是主业务，ETA 是派生信息。
 * 不能因为 ETA 计算失败，导致订单创建、接单、取件失败。
 */
@Service
@RequiredArgsConstructor
public class EtaRecalculateEventServiceImpl
        implements EtaRecalculateEventService {

    private static final Long NOT_DELETED = 0L;

    /**
     * 如果 ETA 配置缺失，位置更新限频默认 60 秒。
     */
    private static final int DEFAULT_RECALCULATE_INTERVAL_SECONDS = 60;

    private final EtaOutboxEventWriter etaOutboxEventWriter;

    private final EtaCacheService etaCacheService;

    private final EtaConfigMapper etaConfigMapper;

    @Value("${campus-runner.organization.default-school-id:1}")
    private Long defaultSchoolId;

    @Value("${campus-runner.organization.default-campus-id:1}")
    private Long defaultCampusId;

    /**
     * 订单创建后触发 ETA 重算。
     */
    @Override
    public void publishOrderCreatedEvent(
            CampusOrder order,
            Long operatorId) {

        publishEvent(
                order,
                EtaTriggerTypeEnum.ORDER_CREATED.getCode(),
                operatorId
        );
    }

    /**
     * 跑腿员接单后触发 ETA 重算。
     */
    @Override
    public void publishOrderAcceptedEvent(
            CampusOrder order,
            Long operatorId) {

        publishEvent(
                order,
                EtaTriggerTypeEnum.ORDER_ACCEPTED.getCode(),
                operatorId
        );
    }

    /**
     * 跑腿员取件后触发 ETA 重算。
     */
    @Override
    public void publishPickedUpEvent(
            CampusOrder order,
            Long operatorId) {

        publishEvent(
                order,
                EtaTriggerTypeEnum.PICKED_UP.getCode(),
                operatorId
        );
    }

    /**
     * 位置变化后触发 ETA 重算。
     *
     * 注意：
     * 跑腿员位置可能几秒上报一次，
     * 所以这里必须用 Redis 做限频。
     */
    @Override
    public void publishLocationUpdatedEventIfNecessary(
            CampusOrder order,
            Long operatorId) {

        validateOrder(order);

        Integer intervalSeconds =
                getRecalculateIntervalSeconds(
                        actualSchoolId(order),
                        actualCampusId(order)
                );

        boolean acquired =
                etaCacheService.tryAcquireRecalculateLock(
                        order.getId(),
                        intervalSeconds
                );

        if (!acquired) {
            /*
             * 短时间内已经触发过 ETA 重算，本次跳过。
             *
             * 这是正常情况，不抛异常。
             */
            return;
        }

        publishEvent(
                order,
                EtaTriggerTypeEnum.LOCATION_UPDATED.getCode(),
                operatorId
        );
    }

    /**
     * 手动触发 ETA 重算。
     */
    @Override
    public void publishManualEvent(
            CampusOrder order,
            Long operatorId) {

        publishEvent(
                order,
                EtaTriggerTypeEnum.MANUAL.getCode(),
                operatorId
        );
    }

    /**
     * 写入 ETA_ORDER_RECALCULATE Outbox 事件。
     *
     * 这个方法必须在业务事务内调用。
     *
     * 如果订单创建/接单/取件事务回滚，
     * outbox_event 也会一起回滚，不会产生脏消息。
     */
    private void publishEvent(
            CampusOrder order,
            String triggerType,
            Long operatorId) {

        validateOrder(order);

        etaOutboxEventWriter.saveOrderRecalculateEvent(
                actualSchoolId(order),
                actualCampusId(order),
                order.getId(),
                order.getOrderNo(),
                triggerType,
                operatorId
        );
    }

    private Integer getRecalculateIntervalSeconds(
            Long schoolId,
            Long campusId) {

        EtaConfig cached =
                etaCacheService.getConfig(
                        schoolId,
                        campusId
                );

        if (cached != null
                && cached.getRecalculateIntervalSeconds() != null
                && cached.getRecalculateIntervalSeconds() > 0) {
            return cached.getRecalculateIntervalSeconds();
        }

        EtaConfig config =
                etaConfigMapper.selectByCampus(
                        schoolId,
                        campusId
                );

        if (config == null || isDeleted(config.getDeleted())) {
            return DEFAULT_RECALCULATE_INTERVAL_SECONDS;
        }

        etaCacheService.putConfig(config);

        if (config.getRecalculateIntervalSeconds() == null
                || config.getRecalculateIntervalSeconds() <= 0) {
            return DEFAULT_RECALCULATE_INTERVAL_SECONDS;
        }

        return config.getRecalculateIntervalSeconds();
    }

    private void validateOrder(
            CampusOrder order) {

        if (order == null
                || order.getId() == null
                || order.getId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算订单不能为空"
            );
        }

        if (order.getOrderNo() == null
                || order.getOrderNo().isBlank()) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "ETA重算订单编号不能为空"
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

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}