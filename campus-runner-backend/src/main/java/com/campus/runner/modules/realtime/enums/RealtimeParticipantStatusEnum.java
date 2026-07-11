package com.campus.runner.modules.realtime.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 会话参与状态。
 */
@Getter
@AllArgsConstructor
public enum RealtimeParticipantStatusEnum {

    ACTIVE("ACTIVE", "正常"),
    LEFT("LEFT", "已离开"),
    MUTED("MUTED", "已禁言");

    private final String code;
    private final String desc;
}