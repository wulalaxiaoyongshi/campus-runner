package com.campus.runner.modules.realtime.websocket;

import com.campus.runner.modules.realtime.config.RealtimeProperties;
import com.campus.runner.modules.realtime.service.RealtimeWebSocketTicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;

import java.util.List;

/**
 * P05 WebSocket 配置。
 *
 * 连接地址：
 * 1. App：   /ws/app?ticket=xxx
 * 2. Admin： /ws/admin?ticket=xxx
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class RealtimeWebSocketConfig
        implements WebSocketConfigurer {

    private static final String LOGIN_TYPE_APP = "APP";

    private static final String LOGIN_TYPE_ADMIN = "ADMIN";

    private final RealtimeProperties realtimeProperties;

    private final RealtimeWebSocketTicketService
            realtimeWebSocketTicketService;

    private final AppRealtimeWebSocketHandler
            appRealtimeWebSocketHandler;

    private final AdminRealtimeWebSocketHandler
            adminRealtimeWebSocketHandler;

    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        List<String> allowedOrigins =
                realtimeProperties
                        .getWebsocket()
                        .getAllowedOrigins();

        String[] origins =
                allowedOrigins == null
                        || allowedOrigins.isEmpty()
                        ? new String[]{"*"}
                        : allowedOrigins.toArray(String[]::new);

        registry.addHandler(
                        appRealtimeWebSocketHandler,
                        realtimeProperties
                                .getWebsocket()
                                .getAppPath()
                )
                .addInterceptors(
                        new RealtimeHandshakeInterceptor(
                                realtimeWebSocketTicketService,
                                LOGIN_TYPE_APP
                        )
                )
                .setAllowedOriginPatterns(origins);

        registry.addHandler(
                        adminRealtimeWebSocketHandler,
                        realtimeProperties
                                .getWebsocket()
                                .getAdminPath()
                )
                .addInterceptors(
                        new RealtimeHandshakeInterceptor(
                                realtimeWebSocketTicketService,
                                LOGIN_TYPE_ADMIN
                        )
                )
                .setAllowedOriginPatterns(origins);
    }

    /**
     * 设置 WebSocket 消息缓冲区大小。
     */
    @Bean
    public ServletServerContainerFactoryBean
    servletServerContainerFactoryBean() {

        ServletServerContainerFactoryBean container =
                new ServletServerContainerFactoryBean();

        Integer maxTextSize =
                realtimeProperties
                        .getWebsocket()
                        .getMaxTextMessageSizeBytes();

        container.setMaxTextMessageBufferSize(maxTextSize);
        container.setMaxBinaryMessageBufferSize(maxTextSize);

        return container;
    }
}