package com.campus.runner.modules.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Set;

@Getter
@AllArgsConstructor
public enum AiOrderDraftStatusEnum {
    PARSING("PARSING", "解析中"),
    NEED_CLARIFICATION("NEED_CLARIFICATION", "待补充"),
    READY_FOR_QUOTE("READY_FOR_QUOTE", "待报价"),
    QUOTED("QUOTED", "已报价"),
    CONFIRMED("CONFIRMED", "已确认"),
    EXPIRED("EXPIRED", "已过期"),
    FAILED("FAILED", "解析失败");

    private final String code;
    private final String desc;

    private static final Set<String> CLARIFIABLE = Set.of(
            NEED_CLARIFICATION.code, READY_FOR_QUOTE.code, QUOTED.code);
    private static final Set<String> DELETABLE = Set.of(
            NEED_CLARIFICATION.code, READY_FOR_QUOTE.code, QUOTED.code, EXPIRED.code, FAILED.code);

    public static boolean canClarify(String code) { return CLARIFIABLE.contains(code); }
    public static boolean canQuote(String code) { return READY_FOR_QUOTE.code.equals(code) || QUOTED.code.equals(code); }
    public static boolean canConfirm(String code) { return QUOTED.code.equals(code); }
    public static boolean canDelete(String code) { return DELETABLE.contains(code); }
}
