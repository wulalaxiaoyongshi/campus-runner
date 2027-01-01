package com.campus.runner.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * 统一业务时间源。
 *
 * 测试时可以注入固定 Clock，避免业务代码直接依赖 LocalDateTime.now()。
 */
@Configuration
public class BusinessClockConfig {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock businessClock(
            @Value("${campus-runner.business-time-zone:Asia/Shanghai}")
            String businessTimeZone) {

        return Clock.system(
                ZoneId.of(businessTimeZone)
        );
    }
}
