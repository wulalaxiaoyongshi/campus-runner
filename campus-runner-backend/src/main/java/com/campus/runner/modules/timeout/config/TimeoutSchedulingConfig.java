package com.campus.runner.modules.timeout.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * P02 定时任务配置。
 *
 * 作用：
 * 1. 启用 Spring @Scheduled。
 * 2. Outbox 发布扫描器依赖该配置。
 */
@Configuration
@EnableScheduling
public class TimeoutSchedulingConfig {
}