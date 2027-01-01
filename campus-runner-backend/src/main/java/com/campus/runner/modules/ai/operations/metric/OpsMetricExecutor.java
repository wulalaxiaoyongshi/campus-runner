package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.modules.ai.support.OpsMetricQueryCommand;

import java.math.BigDecimal;

public interface OpsMetricExecutor {

    String executorCode();

    BigDecimal execute(OpsMetricQueryCommand command);
}
