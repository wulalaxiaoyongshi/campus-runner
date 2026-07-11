package com.campus.runner.modules.realtime.service.impl;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.realtime.config.RealtimeProperties;
import com.campus.runner.modules.realtime.dto.WebSocketTicketRequest;
import com.campus.runner.modules.realtime.enums.RealtimeClientTypeEnum;
import com.campus.runner.modules.realtime.enums.RealtimeParticipantTypeEnum;
import com.campus.runner.modules.realtime.service.RealtimeWebSocketTicketService;
import com.campus.runner.modules.realtime.support.RealtimeRedisKeyBuilder;
import com.campus.runner.modules.realtime.support.RealtimeWsTicketPayload;
import com.campus.runner.modules.realtime.vo.WebSocketTicketVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * WebSocket 一次性 ticket 服务实现。
 *
 * 企业级关键点：
 * 1. WebSocket 握手 URL 只放一次性 ticket，不放长期 Bearer token。
 * 2. ticket 存 Redis，短 TTL。
 * 3. 握手成功后 getAndDelete，保证一次性使用。
 * 4. 签发 ticket 做限频，防止恶意刷 ticket。
 * 5. 签发接口本身做 requestId 幂等。
 */
@Service
@RequiredArgsConstructor
public class RealtimeWebSocketTicketServiceImpl
        implements RealtimeWebSocketTicketService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer APP_USER_STATUS_NORMAL = 1;

    private static final Integer ADMIN_STATUS_NORMAL = 1;

    private static final String LOGIN_TYPE_APP = "APP";

    private static final String LOGIN_TYPE_ADMIN = "ADMIN";

    private final RealtimeProperties realtimeProperties;

    private final RealtimeRedisKeyBuilder redisKeyBuilder;

    private final RedisTemplate<String, Object> redisTemplate;

    private final SysUserMapper sysUserMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WebSocketTicketVO createAppTicket(
            WebSocketTicketRequest request) {

        normalizeTicketRequest(request);

        Long currentUserId =
                getCurrentAppUserId();

        SysUser user =
                sysUserMapper.selectById(currentUserId);

        if (user == null
                || isDeleted(user.getDeleted())
                || !APP_USER_STATUS_NORMAL.equals(
                user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED,
                    "用户不存在或已被禁用"
            );
        }

        String idempotentKey =
                "REALTIME:WS:TICKET:APP:"
                        + currentUserId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("loginType", LOGIN_TYPE_APP);
        hashParams.put("userId", currentUserId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("clientType", request.getClientType());
        hashParams.put("deviceId", request.getDeviceId());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_WS_TICKET_CREATE
                        .getCode(),
                currentUserId,
                String.valueOf(currentUserId),
                requestHash,
                LocalDateTime.now()
                        .plusSeconds(
                                realtimeProperties
                                        .getWebsocket()
                                        .getTicketExpireSeconds()
                        ),
                currentUserId,
                WebSocketTicketVO.class,
                () -> doCreateTicket(
                        LOGIN_TYPE_APP,
                        RealtimeParticipantTypeEnum.USER.getCode(),
                        currentUserId,
                        displayName(user),
                        user.getAvatarUrl(),
                        request,
                        realtimeProperties
                                .getWebsocket()
                                .getAppPath()
                )
        );
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WebSocketTicketVO createAdminTicket(
            WebSocketTicketRequest request) {

        normalizeTicketRequest(request);

        Long currentAdminId =
                getCurrentAdminId();

        AdminUser adminUser =
                adminUserMapper.selectById(currentAdminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())
                || !ADMIN_STATUS_NORMAL.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员不存在或已被禁用"
            );
        }

        String idempotentKey =
                "REALTIME:WS:TICKET:ADMIN:"
                        + currentAdminId
                        + ":"
                        + request.getRequestId();

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put("loginType", LOGIN_TYPE_ADMIN);
        hashParams.put("adminId", currentAdminId);
        hashParams.put("requestId", request.getRequestId());
        hashParams.put("clientType", request.getClientType());
        hashParams.put("deviceId", request.getDeviceId());

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .REALTIME_WS_TICKET_CREATE
                        .getCode(),
                currentAdminId,
                String.valueOf(currentAdminId),
                requestHash,
                LocalDateTime.now()
                        .plusSeconds(
                                realtimeProperties
                                        .getWebsocket()
                                        .getTicketExpireSeconds()
                        ),
                currentAdminId,
                WebSocketTicketVO.class,
                () -> doCreateTicket(
                        LOGIN_TYPE_ADMIN,
                        RealtimeParticipantTypeEnum.ADMIN.getCode(),
                        currentAdminId,
                        displayName(adminUser),
                        null,
                        request,
                        realtimeProperties
                                .getWebsocket()
                                .getAdminPath()
                )
        );
    }

    @Override
    public RealtimeWsTicketPayload consumeTicket(
            String ticket,
            String expectedLoginType) {

        if (!StringUtils.hasText(ticket)) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_TICKET_INVALID,
                    "WebSocket ticket 不能为空"
            );
        }

        String key =
                redisKeyBuilder.wsTicketKey(ticket);

        Object value =
                redisTemplate.opsForValue()
                        .getAndDelete(key);

        if (value == null) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_TICKET_INVALID,
                    "WebSocket 凭证无效或已过期"
            );
        }

        RealtimeWsTicketPayload payload =
                convertTicketPayload(value);

        if (payload == null
                || !expectedLoginType.equals(
                payload.getLoginType())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_TICKET_INVALID,
                    "WebSocket 凭证类型不匹配"
            );
        }

        if (payload.getExpireTime() != null
                && payload.getExpireTime()
                .isBefore(LocalDateTime.now())) {

            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_TICKET_INVALID,
                    "WebSocket 凭证已过期"
            );
        }

        return payload;
    }

    private WebSocketTicketVO doCreateTicket(
            String loginType,
            String userType,
            Long userId,
            String displayName,
            String avatarUrl,
            WebSocketTicketRequest request,
            String wsPath) {

        checkTicketRateLimit(
                loginType,
                userId
        );

        String ticket =
                UUID.randomUUID()
                        .toString()
                        .replace("-", "");

        LocalDateTime now =
                LocalDateTime.now();

        Integer expireSeconds =
                realtimeProperties
                        .getWebsocket()
                        .getTicketExpireSeconds();

        LocalDateTime expireTime =
                now.plusSeconds(expireSeconds);

        RealtimeWsTicketPayload payload =
                RealtimeWsTicketPayload.builder()
                        .loginType(loginType)
                        .userType(userType)
                        .userId(userId)
                        .displayName(displayName)
                        .avatarUrl(avatarUrl)
                        .clientType(request.getClientType())
                        .deviceId(request.getDeviceId())
                        .issuedAt(now)
                        .expireTime(expireTime)
                        .build();

        String ticketKey =
                redisKeyBuilder.wsTicketKey(ticket);

        redisTemplate.opsForValue()
                .set(
                        ticketKey,
                        payload,
                        Duration.ofSeconds(expireSeconds)
                );

        String wsUrl =
                wsPath + "?ticket=" + ticket;

        return WebSocketTicketVO.builder()
                .ticket(ticket)
                .wsPath(wsPath)
                .wsUrl(wsUrl)
                .expireSeconds(expireSeconds)
                .expireTime(expireTime)
                .clientType(request.getClientType())
                .deviceId(request.getDeviceId())
                .build();
    }

    private void checkTicketRateLimit(
            String loginType,
            Long userId) {

        String key =
                redisKeyBuilder.wsTicketRateLimitKey(
                        loginType,
                        userId
                );

        Integer rateLimitSeconds =
                realtimeProperties
                        .getWebsocket()
                        .getTicketRateLimitSeconds();

        Boolean success =
                redisTemplate.opsForValue()
                        .setIfAbsent(
                                key,
                                "1",
                                Duration.ofSeconds(rateLimitSeconds)
                        );

        if (!Boolean.TRUE.equals(success)) {
            throw new BusinessException(
                    ErrorCodeEnum.REALTIME_WS_TICKET_TOO_FREQUENT,
                    "WebSocket 凭证签发过于频繁"
            );
        }
    }

    private void normalizeTicketRequest(
            WebSocketTicketRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "WebSocket ticket 请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setClientType(
                trimToNull(request.getClientType())
        );

        request.setDeviceId(
                trimToNull(request.getDeviceId())
        );

        if (!StringUtils.hasText(request.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (!RealtimeClientTypeEnum.isValid(
                request.getClientType())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "clientType不合法"
            );
        }
    }

    private Long getCurrentAppUserId() {

        Object loginId;

        try {
            loginId =
                    StpKit.APP.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        return parseLoginId(
                loginId,
                "登录用户ID不合法"
        );
    }

    private Long getCurrentAdminId() {

        Object loginId;

        try {
            loginId =
                    StpKit.ADMIN.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        return parseLoginId(
                loginId,
                "管理员登录ID不合法"
        );
    }

    private Long parseLoginId(
            Object loginId,
            String message) {

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    message
            );
        }

        try {
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    message
            );
        }
    }

    @SuppressWarnings("unchecked")
    private RealtimeWsTicketPayload convertTicketPayload(
            Object value) {

        if (value instanceof RealtimeWsTicketPayload payload) {
            return payload;
        }

        if (value instanceof Map<?, ?>) {
            return objectMapper.convertValue(
                    value,
                    RealtimeWsTicketPayload.class
            );
        }

        return objectMapper.convertValue(
                value,
                RealtimeWsTicketPayload.class
        );
    }

    private String displayName(SysUser user) {

        if (StringUtils.hasText(user.getNickname())) {
            return user.getNickname();
        }

        if (StringUtils.hasText(user.getRealName())) {
            return user.getRealName();
        }

        return "用户" + user.getId();
    }

    private String displayName(AdminUser adminUser) {

        if (StringUtils.hasText(adminUser.getRealName())) {
            return adminUser.getRealName();
        }

        if (StringUtils.hasText(adminUser.getUsername())) {
            return adminUser.getUsername();
        }

        return "管理员" + adminUser.getId();
    }

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(StandardCharsets.UTF_8)
                    );

            return HexFormat.of()
                    .formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String trimToNull(String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}