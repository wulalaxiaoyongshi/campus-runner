package com.campus.runner.modules.idempotent.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum IdempotentBizTypeEnum {

    CREATE_ORDER(1, "创建订单"),
    PAY_ORDER(2, "支付"),
    CANCEL_ORDER(3, "取消订单"),
    CONFIRM_COMPLETE(4, "确认完成"),
    WITHDRAW_APPLY(5, "提现申请"),
    WITHDRAW_AUDIT(6, "提现审核"),
    COMPLAINT_HANDLE(7, "投诉处理"),
    ADMIN_FORCE_PROCESS(8, "管理员强制处理"),
    RUNNER_ORDER_OPERATION(9, "跑腿员订单操作"),
    CREATE_COMPLAINT(10,"发起投诉"),
    HANDLE_CANCEL_REQUEST(11, "处理取消申请");
    private final Integer code;
    private final String desc;
}