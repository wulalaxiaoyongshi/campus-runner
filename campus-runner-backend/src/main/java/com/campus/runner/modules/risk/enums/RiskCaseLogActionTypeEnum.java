package com.campus.runner.modules.risk.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum RiskCaseLogActionTypeEnum {

    CREATE("CREATE", "创建案件"),
    ASSIGN("ASSIGN", "分派案件"),
    HANDLE("HANDLE", "处理案件"),
    CLOSE("CLOSE", "关闭案件"),
    APPEAL("APPEAL", "用户申诉");

    private final String code;
    private final String desc;

    public static String getDesc(String code) {
        for (RiskCaseLogActionTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item.desc;
            }
        }
        return "-";
    }
}