package com.campus.runner.modules.ai.enums;

/**
 * 必须与 OpenAPI 中的 SSE 事件名保持一致。
 */
public enum OpsAiSseEventTypeEnum {

    PLAN("plan"),
    TOOL_CALL("tool_call"),
    DATA("data"),
    ANALYSIS_DELTA("analysis_delta"),
    CHART("chart"),
    DONE("done"),
    ERROR("error");

    private final String eventName;

    OpsAiSseEventTypeEnum(String eventName) {
        this.eventName = eventName;
    }

    public String getEventName() {
        return eventName;
    }
}
