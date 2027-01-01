package com.campus.runner.modules.payment.port.ai;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 财务模块向运营AI暴露的只读指标端口。
 */
public interface OpsFinanceMetricQueryPort {

    BigDecimal sumBookedPlatformIncome(LocalDateTime startTime,
                                       LocalDateTime endTime,
                                       Long schoolId,
                                       Long campusId);
}
