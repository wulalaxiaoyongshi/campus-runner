package com.campus.runner.modules.ai.operations.support;

public record OpsAiRequestMetadata(
        String requestMethod,
        String requestUri,
        String requestIp,
        String traceId) {
}
