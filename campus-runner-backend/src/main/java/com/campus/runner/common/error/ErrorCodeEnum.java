package com.campus.runner.common.error;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 全局错误码枚举。
 *
 * 说明：
 * 1. 这里先放系统通用错误码。
 * 2. 后续订单、钱包、提现等模块可以继续追加模块级错误码。
 */
@Getter
@AllArgsConstructor
public enum ErrorCodeEnum implements ErrorCode {

    SUCCESS(200, "success"),

    PARAM_ERROR(10001, "参数校验失败"),
    REQUEST_BODY_ERROR(10002, "请求体格式错误"),
    TOO_MANY_REQUESTS(10003, "请求过于频繁"),
    IDEMPOTENT_REPEAT(10004, "幂等请求重复"),
    DATA_NOT_FOUND(10005, "数据不存在"),
    DATA_EXISTS(10006, "数据已存在"),

    UNAUTHORIZED(20001, "未登录"),
    TOKEN_EXPIRED(20002, "token 已失效"),
    FORBIDDEN(20003, "无权限"),
    TOKEN_INVALID(20004, "token 无效"),

    LOGIN_TOO_FREQUENT(21001, "登录请求过于频繁，请稍后再试"),
    ACCOUNT_TEMP_LOCKED(21002, "账号已临时锁定，请稍后再试"),
    CAPTCHA_REQUIRED(21003, "请输入验证码"),
    CAPTCHA_ERROR(21004, "验证码错误或已过期"),

    WECHAT_LOGIN_FAILED(22001, "微信登录失败"),
    WECHAT_OPENID_EMPTY(22002, "微信 openid 为空"),
    APP_USER_DISABLED(22003, "用户已被禁用"),
    APP_USER_NOT_FOUND(22004, "小程序用户不存在"),
    WECHAT_CODE_EMPTY(22005, "微信登录 code 不能为空"),
    WECHAT_CODE_EXPIRED(22006, "微信登录 code 已过期"),
    WECHAT_SERVICE_ERROR(22007, "微信服务调用异常"),
    APP_USER_CREATE_FAILED(22008, "小程序用户创建失败"),

    USER_NOT_FOUND(30001, "用户不存在"),
    USER_DISABLED(30002, "用户已被禁用"),

    RUNNER_NOT_CERTIFIED(31001, "跑腿员未认证"),
    RUNNER_AUDITING(31002, "跑腿员审核中"),
    RUNNER_FROZEN(31003, "跑腿员已被冻结"),

    ORDER_NOT_FOUND(40001, "订单不存在"),
    ORDER_NOT_BELONG_TO_USER(40002, "订单不属于当前用户"),
    ORDER_STATUS_NOT_ALLOWED(40003, "订单状态不允许当前操作"),
    ORDER_ACCEPTED_BY_OTHERS(40004, "订单已被其他跑腿员接走"),
    RUNNER_CANNOT_ACCEPT_SELF_ORDER(40005, "跑腿员不能接自己的订单"),
    ORDER_TIME_NOT_ALLOWED(40006, "当前时间不允许发布该类型订单"),


    WX_CODE_INVALID(41001, "微信登录凭证无效或已过期"),
    WX_SERVICE_ERROR(41002, "微信服务调用失败"),
    WX_OPENID_EMPTY(41003, "微信 openid 获取失败"),

    COMPLAINT_NOT_FOUND(42001, "投诉记录不存在"),
    COMPLAINT_STATUS_NOT_ALLOWED(42002, "投诉状态不允许当前操作"),
    COMPLAINT_ALREADY_EXISTS(42003, "当前订单已存在待处理投诉"),
    COMPLAINT_EVIDENCE_INVALID(42004, "投诉证据文件不合法"),

    CANCEL_REQUEST_NOT_FOUND(43001, "取消申请不存在"),
    CANCEL_REQUEST_STATUS_NOT_ALLOWED(43002, "取消申请状态不允许当前操作"),
    CANCEL_REQUEST_ORIGIN_STATUS_NOT_FOUND(43003, "无法找到取消申请前的订单状态"),

    WALLET_NOT_FOUND(51001, "钱包不存在"),
    WALLET_BALANCE_NOT_ENOUGH(51002, "钱包余额不足"),
    WALLET_FROZEN(51003, "钱包已被冻结"),
    WALLET_INIT_FAILED(51004, "钱包初始化失败"),

    WITHDRAW_NOT_FOUND(52001, "提现记录不存在"),
    WITHDRAW_STATUS_NOT_ALLOWED(52002, "提现状态不允许当前操作"),
    WITHDRAW_AMOUNT_INVALID(52003, "提现金额不合法"),
    WITHDRAW_ACCOUNT_INVALID(52004, "提现收款账户不合法"),
    WITHDRAW_CONCURRENT_OPERATION(52005, "提现状态已发生变化，请刷新后重试"),

     /**
     * 消息不存在或不属于当前用户。
     *
     * 为防止泄露其他用户消息是否存在，
     * 不区分“消息不存在”和“没有访问权限”。
     */
    MESSAGE_NOT_FOUND(53001, "消息不存在或无权访问"),
    // =========================================================
    // 监控与告警模块：54000 - 54999
    // =========================================================
    MONITOR_ALERT_NOT_FOUND(54001, "业务告警不存在"),
    MONITOR_ALERT_STATUS_NOT_ALLOWED(54002, "业务告警状态不允许当前操作"),
    MONITOR_ALERT_ALREADY_ACKNOWLEDGED(54003, "业务告警已确认"),
    MONITOR_ALERT_ALREADY_RESOLVED(54004, "业务告警已解决"),
    MONITOR_ALERT_DATA_SCOPE_FORBIDDEN(54005, "无权访问该业务告警"),
    MONITOR_QUERY_PARAM_INVALID(54006, "监控查询参数不合法"),

    // =========================================================
    // 订单超时与异步事件模块：55000 - 55999
    // =========================================================

    OUTBOX_EVENT_NOT_FOUND(55001, "Outbox事件不存在"),
    OUTBOX_EVENT_STATUS_NOT_ALLOWED(55002, "Outbox事件状态不允许当前操作"),
    OUTBOX_EVENT_PUBLISH_FAILED(55003, "Outbox事件发布失败"),

    ORDER_TIMEOUT_RULE_NOT_FOUND(55101, "订单超时规则不存在"),
    ORDER_TIMEOUT_RULE_DISABLED(55102, "订单超时规则已禁用"),
    ORDER_TIMEOUT_RULE_STATUS_NOT_ALLOWED(55103, "订单超时规则状态不允许当前操作"),

    ORDER_TIMEOUT_TASK_NOT_FOUND(55201, "订单超时任务不存在"),
    ORDER_TIMEOUT_TASK_STATUS_NOT_ALLOWED(55202, "订单超时任务状态不允许当前操作"),
    ORDER_TIMEOUT_TASK_ALREADY_EXISTS(55203, "订单超时任务已存在"),
    ORDER_TIMEOUT_TASK_PROCESSING_FAILED(55204, "订单超时任务处理失败"),
    ORDER_TIMEOUT_TASK_CONCURRENT_CHANGED(55205, "订单超时任务状态已发生变化，请刷新后重试"),
    ORDER_TIMEOUT_MESSAGE_SEND_FAILED(55206, "订单超时消息发送失败"),
    ORDER_TIMEOUT_COMPENSATION_RUNNING(55207, "订单超时补偿扫描正在执行"),

    // =========================================================
    // P03 评价与信用体系：61000 - 61999
    // =========================================================

    REVIEW_ORDER_NOT_COMPLETED(61001, "订单未完成，不能评价"),
    REVIEW_DEADLINE_EXPIRED(61002, "已超过评价期限"),
    REVIEW_ALREADY_EXISTS(61003, "该订单已评价，请勿重复提交"),
    REVIEW_APPEAL_FORBIDDEN(61004, "无权申诉该评价"),
    REVIEW_APPEAL_PROCESSING_EXISTS(61005, "存在处理中申诉"),
    REVIEW_NOT_FOUND(61006, "评价不存在"),
    REVIEW_STATUS_NOT_ALLOWED(61007, "评价状态不允许当前操作"),
    REVIEW_VISIBILITY_NOT_ALLOWED(61008, "评价可见性不允许当前操作"),
    REVIEW_EVIDENCE_INVALID(61009, "评价证据不合法"),
    REVIEW_RATING_INVALID(61010, "评价评分不合法"),

    REVIEW_APPEAL_NOT_FOUND(61101, "评价申诉不存在"),
    REVIEW_APPEAL_STATUS_NOT_ALLOWED(61102, "评价申诉状态不允许当前操作"),
    REVIEW_APPEAL_CONCURRENT_CHANGED(61103, "评价申诉已被其他管理员处理"),

    CREDIT_RULE_NOT_FOUND(61201, "信用规则不存在"),
    CREDIT_RULE_STATUS_NOT_ALLOWED(61202, "信用规则状态不允许当前操作"),
    CREDIT_ACCOUNT_NOT_FOUND(61203, "信用账户不存在"),
    CREDIT_ACCOUNT_STATUS_NOT_ALLOWED(61204, "信用账户状态不允许当前操作"),
    CREDIT_SCORE_CONCURRENT_CHANGED(61205, "信用账户分数已发生变化，请刷新后重试"),
    CREDIT_RECORD_DUPLICATED(61206, "信用流水已存在，请勿重复提交"),
    CREDIT_ADJUSTMENT_INVALID(61207, "信用分调整参数不合法"),

    // =========================================================
    // P04 统一售后与进度查询：62000 - 62999
    // =========================================================

    AFTER_SALES_CASE_NOT_FOUND(62001, "售后案件不存在"),
    AFTER_SALES_CASE_STATUS_NOT_ALLOWED(62002, "售后案件状态不允许当前操作"),
    AFTER_SALES_CASE_CONCURRENT_CHANGED(62003, "售后案件已发生变化，请刷新后重试"),
    AFTER_SALES_SOURCE_NOT_FOUND(62004, "售后来源业务不存在"),
    AFTER_SALES_SOURCE_DUPLICATED(62005, "售后案件来源已存在"),
    AFTER_SALES_TIMELINE_SAVE_FAILED(62006, "售后时间线保存失败"),
    AFTER_SALES_NOTE_SAVE_FAILED(62007, "售后备注保存失败"),
    AFTER_SALES_ASSIGN_ADMIN_INVALID(62008, "分派管理员不合法"),
    AFTER_SALES_CLOSE_REASON_REQUIRED(62009, "关闭原因不能为空"),
    AFTER_SALES_EVIDENCE_INVALID(62010, "售后证据不合法"),

    COMPLAINT_CONCURRENT_CHANGED(62103, "投诉状态已发生变化，请刷新后重试"),
    COMPLAINT_EVIDENCE_SAVE_FAILED(62104, "投诉证据保存失败"),

    REFUND_RECORD_NOT_FOUND(62201, "退款记录不存在"),
    REFUND_RECORD_FORBIDDEN(62202, "无权查看该退款记录"),

    ORDER_CANCEL_REQUEST_NOT_FOUND(62301, "订单取消申请不存在"),
    ORDER_CANCEL_REQUEST_FORBIDDEN(62302, "无权查看该订单取消申请"),




    SYSTEM_ERROR(99999, "系统异常");

    private final Integer code;
    private final String message;
}
