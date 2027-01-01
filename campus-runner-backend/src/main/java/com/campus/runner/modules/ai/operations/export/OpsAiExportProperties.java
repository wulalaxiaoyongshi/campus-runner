package com.campus.runner.modules.ai.operations.export;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "campus-runner.ai.operations.export")
public class OpsAiExportProperties {

    private String topic = "campus_runner_ai_ops_export";

    private String tag = "OPS_AI_EXPORT_REQUESTED";

    private String consumerGroup =
            "campus-runner-ai-ops-export-consumer-group";

    private int maxRetryCount = 5;

    private long retryIntervalSeconds = 60;

    private long processingLeaseSeconds = 300;

    private boolean compensationEnabled = true;

    private long compensationFixedDelayMs = 30000;

    private int compensationBatchSize = 20;

    private long maxFileSizeBytes = 20L * 1024L * 1024L;

    private String pdfFontPath;
}
