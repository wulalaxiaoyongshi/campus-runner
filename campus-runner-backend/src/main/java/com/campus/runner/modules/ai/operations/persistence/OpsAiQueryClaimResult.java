package com.campus.runner.modules.ai.operations.persistence;

import com.campus.runner.modules.ai.entity.AiOpsQuery;

public record OpsAiQueryClaimResult(
        OpsAiQueryClaimMode mode,
        AiOpsQuery query,
        String processingToken) {

    public boolean replay() {
        return mode == OpsAiQueryClaimMode.REPLAY;
    }
}
