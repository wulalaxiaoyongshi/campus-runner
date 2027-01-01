package com.campus.runner.modules.ai.enums;

import java.util.Arrays;

public enum AiComplaintRecommendedActionEnum {
    REQUEST_USER_EVIDENCE,
    REQUEST_RUNNER_PROOF,
    CHECK_ORDER_STATUS_LOG,
    CHECK_CHAT_HISTORY,
    CHECK_LOCATION_TRACK,
    CHECK_PICKUP_PROOF,
    CHECK_DELIVERY_PROOF,
    CONTACT_USER,
    CONTACT_RUNNER,
    CREATE_AFTER_SALES_CASE,
    MANUAL_REVIEW,
    NO_ACTION;

    public static boolean isAllowed(String value) {
        return value != null && Arrays.stream(values()).anyMatch(item -> item.name().equals(value));
    }
}
