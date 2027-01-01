package com.campus.runner.modules.ai.operations.export;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@EnableConfigurationProperties(OpsAiExportProperties.class)
public class OpsAiExportConfiguration {
}
