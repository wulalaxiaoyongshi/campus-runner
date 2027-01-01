package com.campus.runner.modules.ai.operations.metric;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class OpsMetricExecutorRegistry {

    private final List<OpsMetricExecutor> executors;
    private Map<String, OpsMetricExecutor> executorMap;

    @PostConstruct
    public void initialize() {
        Map<String, OpsMetricExecutor> values = new HashMap<>();
        for (OpsMetricExecutor executor : executors) {
            String code = normalize(executor.executorCode());
            if (values.putIfAbsent(code, executor) != null) {
                throw new IllegalStateException("重复的运营指标执行器：" + code);
            }
        }
        executorMap = Map.copyOf(values);
    }

    public OpsMetricExecutor require(String executorCode) {
        OpsMetricExecutor executor = executorMap.get(normalize(executorCode));
        if (executor == null) {
            throw new BusinessException(OpsAiErrorCode.METRIC_NOT_MAPPED);
        }
        return executor;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
