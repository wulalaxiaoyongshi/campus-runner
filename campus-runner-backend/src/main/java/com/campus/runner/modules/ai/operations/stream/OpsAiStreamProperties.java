package com.campus.runner.modules.ai.operations.stream;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * P16 运营数据 AI 助手流式配置。
 *
 * 对应配置前缀：
 * campus-runner.ai.operations.stream
 */
@Data
@ConfigurationProperties(
        prefix = "campus-runner.ai.operations.stream"
)
public class OpsAiStreamProperties {

    /**
     * SSE 总超时时间，单位秒。
     */
    private long timeoutSeconds = 180;

    /**
     * SSE 心跳间隔，单位秒。
     */
    private long heartbeatSeconds = 15;

    /**
     * 流式任务线程池核心线程数。
     */
    private int corePoolSize = 4;

    /**
     * 流式任务线程池最大线程数。
     */
    private int maxPoolSize = 12;

    /**
     * 流式任务线程池队列容量。
     */
    private int queueCapacity = 100;

    /**
     * 连接 DeepSeek 的超时时间，单位毫秒。
     */
    private int connectTimeoutMillis = 5000;

    /**
     * DeepSeek 流式响应超时时间，单位秒。
     */
    private long responseTimeoutSeconds = 180;

    /**
     * WebClient 单次响应最大缓冲区。
     */
    private int maxBufferBytes = 1024 * 1024;
}