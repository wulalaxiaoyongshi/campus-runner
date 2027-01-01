package com.campus.runner.modules.payment.infrastructure.ai;

import com.campus.runner.modules.payment.mapper.OpsFinanceMetricReadMapper;
import com.campus.runner.modules.payment.port.ai.OpsFinanceMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Repository
@RequiredArgsConstructor
public class OpsFinanceMetricQueryAdapter implements OpsFinanceMetricQueryPort {

    private final OpsFinanceMetricReadMapper mapper;

    @Override
    public BigDecimal sumBookedPlatformIncome(LocalDateTime startTime,
                                              LocalDateTime endTime,
                                              Long schoolId,
                                              Long campusId) {
        BigDecimal value = mapper.sumBookedPlatformIncome(
                startTime, endTime, schoolId, campusId);
        return value == null ? BigDecimal.ZERO : value;
    }
}
