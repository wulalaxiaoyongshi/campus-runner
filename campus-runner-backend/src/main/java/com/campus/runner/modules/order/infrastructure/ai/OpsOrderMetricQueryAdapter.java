package com.campus.runner.modules.order.infrastructure.ai;

import com.campus.runner.modules.order.mapper.OpsOrderMetricReadMapper;
import com.campus.runner.modules.order.port.ai.OpsOrderMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Repository
@RequiredArgsConstructor
public class OpsOrderMetricQueryAdapter implements OpsOrderMetricQueryPort {

    private final OpsOrderMetricReadMapper mapper;

    @Override
    public long countCreatedOrders(LocalDateTime startTime,
                                   LocalDateTime endTime,
                                   Long schoolId,
                                   Long campusId) {
        return nullToZero(mapper.countCreatedOrders(startTime, endTime, schoolId, campusId));
    }

    @Override
    public long countCompletedOrders(LocalDateTime startTime,
                                     LocalDateTime endTime,
                                     Long schoolId,
                                     Long campusId) {
        return nullToZero(mapper.countCompletedOrders(startTime, endTime, schoolId, campusId));
    }

    @Override
    public long countCanceledOrdersFromCreatedCohort(LocalDateTime startTime,
                                                     LocalDateTime endTime,
                                                     Long schoolId,
                                                     Long campusId) {
        return nullToZero(mapper.countCanceledOrdersFromCreatedCohort(
                startTime, endTime, schoolId, campusId));
    }

    @Override
    public BigDecimal averageAcceptSeconds(LocalDateTime startTime,
                                           LocalDateTime endTime,
                                           Long schoolId,
                                           Long campusId) {
        BigDecimal value = mapper.averageAcceptSeconds(startTime, endTime, schoolId, campusId);
        return value == null ? BigDecimal.ZERO : value;
    }

    private long nullToZero(Long value) {
        return value == null ? 0L : value;
    }
}
