package com.campus.runner.modules.realtime.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * P05 实时会话配置。
 *
 * 对应 application.yml：
 *
 * campus-runner.realtime
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.realtime")
public class RealtimeProperties {

    private Websocket websocket = new Websocket();

    private Conversation conversation = new Conversation();

    private Presence presence = new Presence();

    private Location location = new Location();

    @Data
    public static class Websocket {

        /**
         * App WebSocket 路径。
         */
        private String appPath = "/ws/app";

        /**
         * Admin WebSocket 路径。
         */
        private String adminPath = "/ws/admin";

        /**
         * ticket 有效期，单位秒。
         */
        private Integer ticketExpireSeconds = 60;

        /**
         * ticket 签发限频秒数。
         */
        private Integer ticketRateLimitSeconds = 10;

        /**
         * 心跳秒数。
         */
        private Integer heartbeatSeconds = 30;

        /**
         * 最大 WebSocket 文本消息字节数。
         */
        private Integer maxTextMessageSizeBytes = 8192;

        /**
         * 跨域来源。
         */
        private List<String> allowedOrigins = new ArrayList<>();
    }

    @Data
    public static class Conversation {

        /**
         * 单条消息最大长度。
         */
        private Integer maxMessageContentLength = 2000;

        /**
         * 历史消息分页最大条数。
         */
        private Integer maxMessagePageSize = 100;

        /**
         * 消息撤回窗口，单位分钟。
         */
        private Integer recallWindowMinutes = 2;

        /**
         * 订单终态后是否关闭会话。
         */
        private Boolean closeWhenOrderTerminal = true;
    }

    @Data
    public static class Presence {

        /**
         * 在线状态 TTL，单位秒。
         */
        private Integer onlineTtlSeconds = 90;

        /**
         * Redis key 前缀。
         */
        private String redisKeyPrefix = "campus:runner:realtime:";
    }

    @Data
    public static class Location {

        /**
         * 位置上报最小间隔，单位秒。
         */
        private Integer minReportIntervalSeconds = 5;

        /**
         * 最大轨迹点数量。
         */
        private Integer maxTrackPoints = 500;

        /**
         * 最大合理速度，单位米/秒。
         */
        private Integer maxSpeedMeterPerSecond = 20;

        /**
         * 最新位置 Redis 缓存时间。
         */
        private Integer latestLocationTtlSeconds = 1800;
    }
}