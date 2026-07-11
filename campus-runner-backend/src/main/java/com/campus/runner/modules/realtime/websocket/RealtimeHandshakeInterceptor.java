package com.campus.runner.modules.realtime.websocket;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.realtime.service.RealtimeWebSocketTicketService;
import com.campus.runner.modules.realtime.support.RealtimeWsPrincipal;
import com.campus.runner.modules.realtime.support.RealtimeWsTicketPayload;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

/**
 * WebSocket 握手鉴权拦截器。
 * 只接受：
 * /ws/app?ticket=xxx
 * /ws/admin?ticket=xxx
 * 不允许长期 token 直接放 URL。
 * @author cjy
 */
@Slf4j
@RequiredArgsConstructor
public class RealtimeHandshakeInterceptor implements HandshakeInterceptor {

    private final RealtimeWebSocketTicketService
            realtimeWebSocketTicketService;

    private final String expectedLoginType;

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        try {
            String ticket =
                    parseTicket(request.getURI());

            RealtimeWsTicketPayload payload =
                    realtimeWebSocketTicketService
                            .consumeTicket(
                                    ticket,
                                    expectedLoginType
                            );

            RealtimeWsPrincipal principal =
                    RealtimeWsPrincipal.builder()
                            .loginType(payload.getLoginType())
                            .userType(payload.getUserType())
                            .userId(payload.getUserId())
                            .displayName(payload.getDisplayName())
                            .avatarUrl(payload.getAvatarUrl())
                            .clientType(payload.getClientType())
                            .deviceId(payload.getDeviceId())
                            .ticket(ticket)
                            .build();

            attributes.put(
                    RealtimeWsPrincipal
                            .SESSION_ATTRIBUTE_KEY,
                    principal
            );

            return true;

        } catch (BusinessException exception) {
            log.warn(
                    "WebSocket 握手失败: {}",
                    exception.getMessage()
            );
            return false;

        } catch (Exception exception) {
            log.warn(
                    "WebSocket 握手异常",
                    exception
            );
            return false;
        }
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {
        // 不需要额外处理。
    }

    private String parseTicket(URI uri) {

        MultiValueMap<String, String> queryParams =
                UriComponentsBuilder
                        .fromUri(uri)
                        .build()
                        .getQueryParams();

        String ticket =
                queryParams.getFirst("ticket");

        if (!StringUtils.hasText(ticket)) {
            throw new IllegalArgumentException(
                    "ticket不能为空"
            );
        }

        return ticket.trim();
    }
}