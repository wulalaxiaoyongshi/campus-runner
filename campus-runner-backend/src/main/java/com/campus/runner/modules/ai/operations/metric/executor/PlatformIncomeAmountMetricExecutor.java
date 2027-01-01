package com.campus.runner.modules.ai.operations.metric.executor;

import com.campus.runner.modules.ai.operations.metric.OpsMetricExecutor;
import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import com.campus.runner.modules.payment.port.ai.OpsFinanceMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class PlatformIncomeAmountMetricExecutor implements OpsMetricExecutor {
    private final OpsFinanceMetricQueryPort port;
    public String executorCode() { return OpsMetricRegistry.PLATFORM_INCOME_AMOUNT; }
    public BigDecimal execute(OpsMetricQueryCommand c) {
        return port.sumBookedPlatformIncome(
                c.getStartTime(), c.getEndTime(), c.getSchoolId(), c.getCampusId());
    }
}
