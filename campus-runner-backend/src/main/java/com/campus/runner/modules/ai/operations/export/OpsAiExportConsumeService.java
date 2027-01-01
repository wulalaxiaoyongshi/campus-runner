package com.campus.runner.modules.ai.operations.export;

import org.apache.rocketmq.common.message.MessageExt;

public interface OpsAiExportConsumeService {

    OpsAiExportConsumeResult consume(MessageExt messageExt);

    OpsAiExportConsumeResult processJob(
            Long jobId,
            String source
    );
}
