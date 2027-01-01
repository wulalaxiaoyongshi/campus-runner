package com.campus.runner.modules.ai.operations.stream;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * P16 运营数据 AI 助手流式基础设施配置。
 */
@Configuration
@EnableConfigurationProperties(
        OpsAiStreamProperties.class
)
public class OpsAiStreamConfiguration {

    /**
     * 运营 AI 流式任务独立线程池。
     */
    @Bean("opsAiStreamExecutor")
    public TaskExecutor opsAiStreamExecutor(
            OpsAiStreamProperties properties
    ) {
        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setThreadNamePrefix(
                "ops-ai-stream-"
        );

        executor.setCorePoolSize(
                properties.getCorePoolSize()
        );

        executor.setMaxPoolSize(
                properties.getMaxPoolSize()
        );

        executor.setQueueCapacity(
                properties.getQueueCapacity()
        );

        executor.setWaitForTasksToCompleteOnShutdown(
                true
        );

        executor.setAwaitTerminationSeconds(30);

        executor.setRejectedExecutionHandler(
                new ThreadPoolExecutor.AbortPolicy()
        );

        executor.initialize();

        return executor;
    }

    /**
     * SSE 心跳调度器。
     */
    @Bean("opsAiHeartbeatScheduler")
    public TaskScheduler opsAiHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler =
                new ThreadPoolTaskScheduler();

        scheduler.setThreadNamePrefix(
                "ops-ai-heartbeat-"
        );

        scheduler.setPoolSize(2);

        scheduler.setWaitForTasksToCompleteOnShutdown(
                false
        );

        scheduler.initialize();

        return scheduler;
    }

    /**
     * 调用 DeepSeek 流式接口的 WebClient。
     */
    @Bean("opsAiStreamingWebClient")
    public WebClient opsAiStreamingWebClient(
            OpsAiStreamProperties properties
    ) {
        HttpClient httpClient =
                HttpClient.create()
                        .option(
                                ChannelOption
                                        .CONNECT_TIMEOUT_MILLIS,
                                properties
                                        .getConnectTimeoutMillis()
                        )
                        .responseTimeout(
                                Duration.ofSeconds(
                                        properties
                                                .getResponseTimeoutSeconds()
                                )
                        )
                        .doOnConnected(connection ->
                                connection
                                        .addHandlerLast(
                                                new ReadTimeoutHandler(
                                                        properties
                                                                .getResponseTimeoutSeconds(),
                                                        TimeUnit.SECONDS
                                                )
                                        )
                                        .addHandlerLast(
                                                new WriteTimeoutHandler(
                                                        properties
                                                                .getResponseTimeoutSeconds(),
                                                        TimeUnit.SECONDS
                                                )
                                        )
                        );

        ExchangeStrategies strategies =
                ExchangeStrategies.builder()
                        .codecs(configurer ->
                                configurer
                                        .defaultCodecs()
                                        .maxInMemorySize(
                                                properties
                                                        .getMaxBufferBytes()
                                        )
                        )
                        .build();

        return WebClient.builder()
                .clientConnector(
                        new ReactorClientHttpConnector(
                                httpClient
                        )
                )
                .exchangeStrategies(strategies)
                .build();
    }
}