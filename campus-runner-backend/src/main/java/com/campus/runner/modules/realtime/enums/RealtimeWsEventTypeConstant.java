package com.campus.runner.modules.realtime.enums;

/**
 * WebSocket 事件类型常量。
 *
 * 与接口文档 x-realtime-contracts 保持一致。
 */
public final class RealtimeWsEventTypeConstant {

    private RealtimeWsEventTypeConstant() {
    }

    // 客户端事件
    public static final String PING = "PING";
    public static final String CHAT_SEND = "CHAT.SEND";
    public static final String CHAT_READ = "CHAT.READ";
    public static final String PRESENCE_UPDATE = "PRESENCE.UPDATE";
    public static final String RUNNER_LOCATION_UPDATE = "RUNNER.LOCATION.UPDATE";
    public static final String SUBSCRIBE_ORDER = "SUBSCRIBE.ORDER";

    // 服务端事件
    public static final String PONG = "PONG";
    public static final String CHAT_MESSAGE_CREATED = "CHAT.MESSAGE.CREATED";
    public static final String CHAT_MESSAGE_STATUS = "CHAT.MESSAGE.STATUS";
    public static final String ORDER_STATUS_CHANGED = "ORDER.STATUS.CHANGED";
    public static final String RUNNER_LOCATION_CHANGED = "RUNNER.LOCATION.CHANGED";
    public static final String ALERT_CREATED = "ALERT.CREATED";

    // 系统事件
    public static final String WS_CONNECTED = "WS.CONNECTED";
    public static final String WS_ERROR = "WS.ERROR";
}