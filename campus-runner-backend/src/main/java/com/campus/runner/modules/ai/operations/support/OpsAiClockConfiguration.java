package com.campus.runner.modules.ai.operations.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class OpsAiClockConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock opsAiClock(
            @Value("${campus-runner.business-time-zone:Asia/Shanghai}")
            String zoneId) {
        return Clock.system(ZoneId.of(zoneId));
    }
}
