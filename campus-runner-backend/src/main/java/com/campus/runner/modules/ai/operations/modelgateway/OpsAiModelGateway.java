package com.campus.runner.modules.ai.operations.modelgateway;

import com.campus.runner.modules.ai.operations.model.OpsAiModelCallResult;

public interface OpsAiModelGateway {

    OpsAiModelCallResult chat(
            String stage,
            String systemPrompt,
            String userPrompt,
            Integer promptVersion);
}
