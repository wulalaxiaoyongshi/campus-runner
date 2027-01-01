package com.campus.runner.modules.ai.operations.export;

import lombok.Builder;

@Builder
public record OpsAiExportConsumeResult(
        Long jobId,
        String jobNo,
        boolean success,
        boolean skipped,
        Long fileId,
        String message
) {
}
