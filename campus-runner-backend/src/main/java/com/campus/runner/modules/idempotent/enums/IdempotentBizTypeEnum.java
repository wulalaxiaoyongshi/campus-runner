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
    HANDLE_CANCEL_REQUEST(11, "处理取消申请"),
    MONITOR_ALERT_HANDLE(12, "监控告警处理"),
    ORDER_TIMEOUT_ADMIN_OPERATION(13, "订单超时后台操作"),
    ORDER_TIMEOUT_CONSUME(14, "订单超时消息消费"),
    OUTBOX_EVENT_PUBLISH(15, "Outbox事件发布"),

    REVIEW_CREATE(20, "提交订单评价"),
    REVIEW_APPEAL_CREATE(21, "发起评价申诉"),
    REVIEW_ADMIN_OPERATION(22, "评价后台操作"),
    CREDIT_RULE_UPDATE(23, "信用规则修改"),
    CREDIT_ADJUSTMENT(24, "人工调整信用分"),


    AFTER_SALES_COMPLAINT_EVIDENCE(30, "补充投诉证据"),
    AFTER_SALES_COMPLAINT_CANCEL(31, "撤回投诉"),
    AFTER_SALES_ADMIN_ASSIGN(32, "售后案件分派"),
    AFTER_SALES_ADMIN_NOTE(33, "添加售后备注"),
    AFTER_SALES_ADMIN_CLOSE(34, "关闭售后案件");
    private final Integer code;
    private final String desc;
}