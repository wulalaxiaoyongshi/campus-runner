package com.campus.runner.modules.ai.operations.support;

import java.time.LocalDateTime;

public record OpsAiQueryWindow(
        LocalDateTime startTime,
        LocalDateTime endTime) {
}
