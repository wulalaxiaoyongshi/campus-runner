package com.campus.runner.modules.order.port.ai;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单模块向运营AI暴露的只读指标端口。
 */
public interface OpsOrderMetricQueryPort {

    long countCreatedOrders(LocalDateTime startTime,
                            LocalDateTime endTime,
                            Long schoolId,
                            Long campusId);

    long countCompletedOrders(LocalDateTime startTime,
                              LocalDateTime endTime,
                              Long schoolId,
                              Long campusId);

    long countCanceledOrdersFromCreatedCohort(LocalDateTime startTime,
                                              LocalDateTime endTime,
                                              Long schoolId,
                                              Long campusId);

    BigDecimal averageAcceptSeconds(LocalDateTime startTime,
                                    LocalDateTime endTime,
                                    Long schoolId,
                                    Long campusId);
}
