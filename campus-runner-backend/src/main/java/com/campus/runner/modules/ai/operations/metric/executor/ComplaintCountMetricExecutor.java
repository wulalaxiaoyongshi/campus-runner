package com.campus.runner.modules.ai.operations.metric.executor;

import com.campus.runner.modules.ai.operations.metric.OpsMetricExecutor;
import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;
import com.campus.runner.modules.ai.support.OpsMetricRegistry;
import com.campus.runner.modules.order.port.ai.OpsComplaintMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class ComplaintCountMetricExecutor implements OpsMetricExecutor {
    private final OpsComplaintMetricQueryPort port;
    public String executorCode() { return OpsMetricRegistry.COMPLAINT_COUNT; }
    public BigDecimal execute(OpsMetricQueryCommand c) {
        return BigDecimal.valueOf(port.countComplaints(
                c.getStartTime(), c.getEndTime(), c.getSchoolId(), c.getCampusId()));
    }
}
