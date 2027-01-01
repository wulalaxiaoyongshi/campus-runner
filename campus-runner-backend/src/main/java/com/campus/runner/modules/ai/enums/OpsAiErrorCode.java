package com.campus.runner.modules.ai.enums;

import com.campus.runner.common.error.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum OpsAiErrorCode implements ErrorCode {

    SESSION_NOT_FOUND(73001, "运营AI会话不存在"),
    SESSION_STATUS_NOT_ALLOWED(73002, "运营AI会话状态不允许当前操作"),

    QUERY_NOT_FOUND(73011, "运营AI查询不存在"),
    QUERY_STATUS_NOT_ALLOWED(73012, "运营AI查询状态不允许当前操作"),
    QUERY_CONCURRENT_CHANGED(73013, "运营AI查询状态已发生变化，请刷新后重试"),
    QUERY_PLAN_INVALID(73014, "运营AI查询计划不合法"),
    QUERY_BLOCKED(73015, "查询内容不符合运营AI安全策略"),
    QUERY_PROCESSING(73016, "运营AI查询正在处理中"),
    QUERY_FAILED(73017, "运营AI查询执行失败"),

    DATA_SCOPE_FORBIDDEN(73021, "无权访问该学校或校区的数据"),
    TIME_RANGE_INVALID(73022, "查询时间范围不合法"),
    TIME_RANGE_TOO_LARGE(73023, "查询时间范围超过允许上限"),

    METRIC_NOT_FOUND(73031, "运营指标不存在"),
    METRIC_DISABLED(73032, "运营指标已禁用"),
    METRIC_NOT_MAPPED(73033, "问题无法映射到受控运营指标"),
    METRIC_PERMISSION_FORBIDDEN(73034, "无权执行该运营指标"),
    METRIC_EXECUTE_FAILED(73035, "运营指标查询失败"),

    MODEL_PLAN_FAILED(73041, "运营AI查询规划失败"),
    MODEL_ANALYSIS_FAILED(73042, "运营AI结果分析失败"),
    TOKEN_QUOTA_EXCEEDED(73043, "运营AI Token配额已用尽"),

    STREAM_ALREADY_PROCESSING(73051, "该流式查询正在处理中"),
    STREAM_SEND_FAILED(73052, "运营AI流式结果发送失败"),

    FEEDBACK_TYPE_INVALID(73101, "运营AI反馈类型不合法"),
    FEEDBACK_COMMENT_TOO_LONG(73102, "运营AI反馈说明过长"),

    UNSUPPORTED_EXPORT_FORMAT(73201, "不支持的运营AI导出格式"),
    EXPORT_JOB_NOT_FOUND(73202, "运营AI导出任务不存在"),
    EXPORT_JOB_STATUS_NOT_ALLOWED(73203, "运营AI导出任务状态不允许当前操作"),
    EXPORT_JOB_CONCURRENT_CHANGED(73204, "运营AI导出任务状态已发生变化"),
    EXPORT_QUERY_NOT_READY(73205, "运营AI查询尚未成功，不能导出"),
    EXPORT_FILE_GENERATE_FAILED(73206, "运营AI导出文件生成失败"),
    EXPORT_FILE_SAVE_FAILED(73207, "运营AI导出文件保存失败"),

    IDEMPOTENCY_KEY_INVALID(73301, "Idempotency-Key长度必须为8到64位"),
    REQUEST_ID_NOT_MATCH(73302, "Idempotency-Key与requestId不一致"),
    IDEMPOTENCY_REQUEST_CONFLICT(73303, "相同幂等键对应的请求参数不一致"),
    IDEMPOTENCY_STATE_INVALID(73304, "运营AI幂等状态不一致");

    private final Integer code;
    private final String message;
}
