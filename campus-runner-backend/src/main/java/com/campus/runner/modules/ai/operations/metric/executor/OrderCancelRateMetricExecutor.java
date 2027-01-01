package com.campus.runner.modules.ai.operations.metric.executor;

import com.campus.runner.modules.ai.operations.metric.OpsMetricExecutor;
import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import com.campus.runner.modules.order.port.ai.OpsOrderMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
@RequiredArgsConstructor
public class OrderCancelRateMetricExecutor implements OpsMetricExecutor {
    private final OpsOrderMetricQueryPort port;
    public String executorCode() { return OpsMetricRegistry.ORDER_CANCEL_RATE; }
    public BigDecimal execute(OpsMetricQueryCommand c) {
        long total = port.countCreatedOrders(
                c.getStartTime(), c.getEndTime(), c.getSchoolId(), c.getCampusId());
        if (total == 0L) {
            return BigDecimal.ZERO;
        }
        long canceled = port.countCanceledOrdersFromCreatedCohort(
                c.getStartTime(), c.getEndTime(), c.getSchoolId(), c.getCampusId());
        return BigDecimal.valueOf(canceled)
                .divide(BigDecimal.valueOf(total), 8, RoundingMode.HALF_UP);
    }
}
