package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 位置上报来源。
 */
@Getter
@AllArgsConstructor
public enum RealtimeLocationSourceTypeEnum {

    REST("REST", "REST接口"),
    WEBSOCKET("WEBSOCKET", "WebSocket");

    private final String code;
    private final String desc;
}