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

    // =========================================================
// P05 实时会话、WebSocket 与位置轨迹：63000 - 63999
// =========================================================

    REALTIME_WS_TICKET_TOO_FREQUENT(63001, "WebSocket 凭证签发过于频繁"),
    REALTIME_CONVERSATION_CLOSED_OR_MUTED(63002, "会话已关闭或被禁言"),
    REALTIME_WS_TICKET_INVALID(63003, "WebSocket 凭证无效或已过期"),
    REALTIME_CONVERSATION_NOT_FOUND(63004, "会话不存在"),
    REALTIME_CONVERSATION_FORBIDDEN(63005, "无权访问该会话"),
    REALTIME_MESSAGE_NOT_FOUND(63006, "实时消息不存在"),
    REALTIME_MESSAGE_CONTENT_EMPTY(63007, "消息内容不能为空"),
    REALTIME_MESSAGE_TYPE_INVALID(63008, "消息类型不合法"),
    REALTIME_MESSAGE_TOO_LONG(63009, "消息内容过长"),
    REALTIME_MESSAGE_RECALL_NOT_ALLOWED(63010, "当前消息不允许撤回"),
    REALTIME_ORDER_STATUS_NOT_ALLOWED(63011, "订单状态不允许实时操作"),
    REALTIME_LOCATION_FORBIDDEN(63012, "无权上报或查看该订单位置"),
    REALTIME_LOCATION_TOO_FREQUENT(63013, "位置上报过于频繁"),
    REALTIME_LOCATION_INVALID(63014, "位置参数不合法"),
    REALTIME_LOCATION_NOT_FOUND(63015, "暂未获取到跑腿员位置"),
    REALTIME_PRESENCE_NOT_FOUND(63016, "在线状态不存在"),
    REALTIME_MODERATION_NOT_ALLOWED(63017, "当前会话不允许该处置操作"),
    REALTIME_WS_SEND_FAILED(63018, "WebSocket 消息发送失败"),
    REALTIME_FILE_INVALID(63019, "消息文件不合法"),
    REALTIME_CLIENT_MESSAGE_DUPLICATED(63020, "客户端消息已提交，请勿重复发送"),

    // =========================================================
    // P06 智能定价规则版：64000 - 64999
    // =========================================================

    PRICING_RULE_NOT_FOUND(64001, "定价规则不存在"),
    PRICING_RULE_CODE_DUPLICATED(64002, "定价规则编码已存在"),
    PRICING_RULE_STATUS_NOT_ALLOWED(64003, "定价规则状态不允许当前操作"),
    PRICING_RULE_CONCURRENT_CHANGED(64004, "定价规则已发生变化，请刷新后重试"),
    PRICING_RULE_INVALID(64005, "定价规则配置不合法"),
    PRICING_RULE_CONDITION_INVALID(64006, "定价规则条件不合法"),
    PRICING_CALCULATION_FAILED(64007, "订单价格计算失败"),

    PRICE_QUOTE_NOT_FOUND(64101, "价格报价不存在"),
    PRICE_QUOTE_FORBIDDEN(64102, "无权访问该价格报价"),
    PRICE_QUOTE_EXPIRED(64103, "价格报价已过期"),
    PRICE_QUOTE_STATUS_NOT_ALLOWED(64104, "价格报价状态不允许当前操作"),
    PRICE_QUOTE_CONCURRENT_CHANGED(64105, "价格报价已发生变化，请刷新后重试"),
    PRICE_QUOTE_INPUT_NOT_MATCH_ORDER(64106, "报价信息与订单信息不一致"),
    PRICE_QUOTE_COMPONENT_SAVE_FAILED(64107, "报价明细保存失败"),


    // =========================================================
    // P07 ETA 配送时间预测 65000-65999
    // =========================================================

    ETA_CONFIG_NOT_FOUND(65001, "ETA配置不存在"),
    ETA_CONFIG_CONCURRENT_CHANGED(65002, "ETA配置已发生变化，请刷新后重试"),
    ETA_CONFIG_INVALID(65003, "ETA配置不合法"),

    ETA_LOCATION_COORDINATE_MISSING(65101, "地点经纬度未配置，无法计算ETA"),
    ETA_LOCATION_COORDINATE_INVALID(65102, "地点经纬度不合法"),
    ETA_DISTANCE_CALCULATION_FAILED(65103, "ETA距离计算失败"),
    ETA_CALCULATION_FAILED(65104, "ETA计算失败"),

    ETA_PREDICTION_NOT_FOUND(65201, "ETA预测记录不存在"),
    ETA_ORDER_FORBIDDEN(65202, "无权访问该订单ETA"),
    ETA_ORDER_STATUS_NOT_ALLOWED(65203, "订单当前状态不允许计算ETA"),

    ETA_BACKTEST_JOB_NOT_FOUND(65301, "ETA回测任务不存在"),
    ETA_BACKTEST_JOB_DUPLICATED(65302, "ETA回测任务已提交，请勿重复提交"),
    ETA_BACKTEST_TIME_RANGE_INVALID(65303, "ETA回测时间范围不合法"),
    ETA_BACKTEST_STATUS_NOT_ALLOWED(65304, "ETA回测任务状态不允许当前操作"),

    ETA_MODEL_METRIC_NOT_FOUND(65401, "ETA模型指标不存在"),


    // =========================================================
    // P08 智能派单与订单推荐：66000 - 66999
    // =========================================================

    DISPATCH_CONFIG_NOT_FOUND(66001, "智能派单配置不存在"),
    DISPATCH_CONFIG_INVALID(66002, "智能派单配置不合法"),
    DISPATCH_CONFIG_CONCURRENT_CHANGED(66003, "智能派单配置已发生变化，请刷新后重试"),

    DISPATCH_TASK_NOT_FOUND(66101, "派单任务不存在"),
    DISPATCH_TASK_STATUS_NOT_ALLOWED(66102, "派单任务状态不允许当前操作"),
    DISPATCH_TASK_DUPLICATED(66103, "派单任务已存在，请勿重复提交"),
    DISPATCH_TASK_CONCURRENT_CHANGED(66104, "派单任务状态已发生变化，请刷新后重试"),
    DISPATCH_TASK_EXECUTE_FAILED(66105, "派单任务执行失败"),

    DISPATCH_ORDER_NOT_FOUND(66201, "派单订单不存在"),
    DISPATCH_ORDER_STATUS_NOT_ALLOWED(66202, "订单当前状态不允许派单"),
    DISPATCH_ORDER_ALREADY_ASSIGNED(66203, "订单已分派跑腿员"),
    DISPATCH_ORDER_NOT_PAID(66204, "订单未支付，不能派单"),
    DISPATCH_ORDER_FUND_STATUS_INVALID(66205, "订单资金状态不允许派单"),

    DISPATCH_RUNNER_NOT_FOUND(66301, "跑腿员不存在"),
    DISPATCH_RUNNER_STATUS_NOT_ALLOWED(66302, "跑腿员状态不允许派单"),
    DISPATCH_RUNNER_CANNOT_ACCEPT_SELF_ORDER(66303, "跑腿员不能接自己的订单"),
    DISPATCH_RUNNER_CANDIDATE_EMPTY(66304, "暂无可用候选跑腿员"),

    DISPATCH_CANDIDATE_NOT_FOUND(66401, "派单候选人不存在"),
    DISPATCH_CANDIDATE_CALC_FAILED(66402, "派单候选人计算失败"),

    DISPATCH_RECOMMENDATION_NOT_FOUND(66501, "推荐记录不存在"),
    DISPATCH_RECOMMENDATION_FORBIDDEN(66502, "无权访问该推荐记录"),
    DISPATCH_RECOMMENDATION_EXPIRED(66503, "推荐记录已过期"),
    DISPATCH_RECOMMENDATION_FEEDBACK_DUPLICATED(66504, "推荐反馈已提交，请勿重复提交"),
    DISPATCH_RECOMMENDATION_FEEDBACK_INVALID(66505, "推荐反馈不合法"),


    // =========================================================
    // P09 异常交易与风控：67000 - 67999
    // =========================================================

    RISK_BLACKLIST_NOT_FOUND(67001, "风险名单不存在"),
    RISK_BLACKLIST_DUPLICATED(67002, "风险名单已存在"),
    RISK_BLACKLIST_STATUS_NOT_ALLOWED(67003, "风险名单状态不允许当前操作"),
    RISK_BLACKLIST_SUBJECT_INVALID(67004, "风险名单主体不合法"),
    RISK_BLACKLIST_CONCURRENT_CHANGED(67005, "风险名单已发生变化，请刷新后重试"),

    RISK_RULE_NOT_FOUND(67101, "风控规则不存在"),
    RISK_RULE_CODE_DUPLICATED(67102, "风控规则编码已存在"),
    RISK_RULE_STATUS_NOT_ALLOWED(67103, "风控规则状态不允许当前操作"),
    RISK_RULE_CONDITION_INVALID(67104, "风控规则条件配置不合法"),
    RISK_RULE_ACTION_INVALID(67105, "风控规则动作配置不合法"),
    RISK_RULE_CONCURRENT_CHANGED(67106, "风控规则已发生变化，请刷新后重试"),

    RISK_EVENT_NOT_FOUND(67201, "风险事件不存在"),
    RISK_EVENT_STATUS_NOT_ALLOWED(67202, "风险事件状态不允许当前操作"),
    RISK_EVENT_CREATE_FAILED(67203, "风险事件创建失败"),
    RISK_EVENT_FORBIDDEN(67204, "无权访问该风险事件"),

    RISK_CASE_NOT_FOUND(67301, "风控案件不存在"),
    RISK_CASE_STATUS_NOT_ALLOWED(67302, "风控案件状态不允许当前操作"),
    RISK_CASE_ASSIGN_ADMIN_INVALID(67303, "分派管理员不合法"),
    RISK_CASE_CONCURRENT_CHANGED(67304, "风控案件已发生变化，请刷新后重试"),
    RISK_CASE_HANDLE_RESULT_INVALID(67305, "风控案件处理结果不合法"),
    RISK_CASE_LOG_SAVE_FAILED(67306, "风控案件日志保存失败"),

    RISK_APPEAL_NOT_FOUND(67401, "风控申诉不存在"),
    RISK_APPEAL_FORBIDDEN(67402, "无权访问该风控申诉"),
    RISK_APPEAL_DUPLICATED(67403, "已存在风控申诉，请勿重复提交"),
    RISK_APPEAL_STATUS_NOT_ALLOWED(67404, "风控申诉状态不允许当前操作"),
    RISK_APPEAL_CONCURRENT_CHANGED(67405, "风控申诉已发生变化，请刷新后重试"),

    RISK_DEVICE_CONTEXT_INVALID(67501, "设备上下文参数不合法"),
    RISK_DEVICE_CONTEXT_TOO_FREQUENT(67502, "设备上下文上报过于频繁"),
    RISK_DEVICE_FINGERPRINT_INVALID(67503, "设备指纹不合法"),

    RISK_STATISTICS_QUERY_INVALID(67601, "风控统计查询参数不合法"),

    RISK_ASYNC_MESSAGE_INVALID(67701, "风控异步消息不合法"),
    RISK_ASYNC_ANALYZE_FAILED(67702, "风控异步分析失败"),

    // =========================================================
    // P09 OCR 识别任务：67800 - 67899
    // =========================================================

    OCR_JOB_NOT_FOUND(67801, "OCR任务不存在"),
    OCR_JOB_FORBIDDEN(67802, "无权访问该OCR任务"),
    OCR_JOB_STATUS_NOT_ALLOWED(67803, "OCR任务状态不允许当前操作"),
    OCR_JOB_CONCURRENT_CHANGED(67804, "OCR任务状态已发生变化，请刷新后重试"),
    OCR_TYPE_INVALID(67805, "OCR类型不合法"),
    OCR_BUSINESS_TYPE_INVALID(67806, "OCR业务类型不合法"),
    OCR_FILE_INVALID(67807, "OCR文件不合法"),
    OCR_FILE_FORBIDDEN(67808, "无权使用该文件创建OCR任务"),
    OCR_PROVIDER_FAILED(67809, "OCR服务调用失败"),
    OCR_FIELD_SAVE_FAILED(67810, "OCR字段结果保存失败"),
    OCR_REVIEW_DECISION_INVALID(67811, "OCR复核决定不合法"),
    OCR_REVIEW_LOG_SAVE_FAILED(67812, "OCR复核日志保存失败"),
    OCR_RETRY_LIMIT_EXCEEDED(67813, "OCR任务重试次数已达上限"),

    // P14 intelligent complaint assistant. OpenAPI reserves 67011-67012.
    AI_COMPLAINT_ORDER_FORBIDDEN(67011, "订单不属于当前用户"),
    AI_COMPLAINT_TEXT_UNANALYZABLE(67012, "投诉文本无法分析"),
    AI_COMPLAINT_ANALYSIS_NOT_FOUND(67901, "投诉AI分析不存在"),
    AI_COMPLAINT_ANALYSIS_PROCESSING(67902, "投诉AI分析正在生成"),
    AI_COMPLAINT_ANALYSIS_STATUS_INVALID(67903, "投诉AI分析状态异常"),
    AI_COMPLAINT_MODEL_RESULT_INVALID(67904, "投诉AI分析结果无效"),
    AI_COMPLAINT_FEEDBACK_INVALID(67905, "投诉AI分析反馈类型不合法"),
    AI_COMPLAINT_ANALYSIS_CONFLICT(67906, "投诉AI分析并发冲突，请稍后重试"),

    // =========================================================
    // P11 AI 模型配置、Prompt 与 Tool Calling 基座：68000 - 68999
    // =========================================================

    AI_MODEL_CONFIG_NOT_FOUND(68001, "AI模型配置不存在"),
    AI_MODEL_CONFIG_INVALID(68002, "AI模型配置不合法"),
    AI_MODEL_CONFIG_CONCURRENT_CHANGED(68003, "AI模型配置已发生变化，请刷新后重试"),
    AI_MODEL_CONFIG_DISABLED(68004, "AI模型配置已禁用"),
    AI_PROVIDER_NOT_SUPPORTED(68005, "AI模型供应商暂不支持"),
    AI_SECRET_REF_INVALID(68006, "AI模型密钥引用不合法"),

    AI_PROMPT_TEMPLATE_NOT_FOUND(68101, "AI Prompt模板不存在"),
    AI_PROMPT_TEMPLATE_INVALID(68102, "AI Prompt模板不合法"),
    AI_PROMPT_TEMPLATE_STATUS_NOT_ALLOWED(68103, "AI Prompt模板状态不允许当前操作"),

    AI_TOOL_NOT_FOUND(68201, "AI工具不存在"),
    AI_TOOL_CONFIG_INVALID(68202, "AI工具配置不合法"),
    AI_TOOL_CONCURRENT_CHANGED(68203, "AI工具配置已发生变化，请刷新后重试"),
    AI_TOOL_DISABLED(68204, "AI工具已禁用"),
    AI_TOOL_RISK_LEVEL_NOT_ALLOWED(68205, "AI工具风险等级不允许当前操作"),

    AI_TOOL_CALL_LOG_NOT_FOUND(68301, "AI工具调用日志不存在"),
    AI_TOOL_CALL_LOG_QUERY_INVALID(68302, "AI工具调用日志查询参数不合法"),

    AI_SESSION_NOT_FOUND(68401, "AI会话不存在"),
    AI_SESSION_STATUS_NOT_ALLOWED(68402, "AI会话状态不允许当前操作"),

    // =========================================================
    // P12 AI 知识库、RAG 与向量索引：68500 - 68999
    // =========================================================

    AI_KNOWLEDGE_DOCUMENT_NOT_FOUND(68501, "知识文档不存在"),
    AI_KNOWLEDGE_DOCUMENT_INVALID(68502, "知识文档参数不合法"),
    AI_KNOWLEDGE_DOCUMENT_STATUS_NOT_ALLOWED(68503, "知识文档状态不允许当前操作"),
    AI_KNOWLEDGE_DOCUMENT_CONCURRENT_CHANGED(68504, "知识文档已发生变化，请刷新后重试"),
    AI_KNOWLEDGE_DOCUMENT_DUPLICATED(68505, "知识文档已存在"),
    AI_KNOWLEDGE_DOCUMENT_FILE_INVALID(68506, "知识文档来源文件不合法"),
    AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY(68507, "知识文档内容不能为空"),
    AI_KNOWLEDGE_DOCUMENT_DELETE_NOT_ALLOWED(68508, "当前知识文档不允许删除"),
    AI_KNOWLEDGE_DOCUMENT_PUBLISH_NOT_ALLOWED(68509, "当前知识文档不允许发布"),
    AI_KNOWLEDGE_DOCUMENT_OFFLINE_NOT_ALLOWED(68510, "当前知识文档不允许下线"),

    AI_KNOWLEDGE_VERSION_NOT_FOUND(68601, "知识文档版本不存在"),
    AI_KNOWLEDGE_VERSION_INVALID(68602, "知识文档版本不合法"),
    AI_KNOWLEDGE_VERSION_STATUS_NOT_ALLOWED(68603, "知识文档版本状态不允许当前操作"),
    AI_KNOWLEDGE_VERSION_CREATE_FAILED(68604, "知识文档版本创建失败"),

    AI_KNOWLEDGE_CHUNK_NOT_FOUND(68701, "知识切片不存在"),
    AI_KNOWLEDGE_CHUNK_QUERY_INVALID(68702, "知识切片查询参数不合法"),
    AI_KNOWLEDGE_CHUNK_SAVE_FAILED(68703, "知识切片保存失败"),

    AI_INDEX_JOB_NOT_FOUND(68801, "知识库索引任务不存在"),
    AI_INDEX_JOB_STATUS_NOT_ALLOWED(68802, "知识库索引任务状态不允许当前操作"),
    AI_INDEX_JOB_DUPLICATED(68803, "知识库索引任务已存在，请勿重复提交"),
    AI_INDEX_JOB_CONCURRENT_CHANGED(68804, "知识库索引任务已发生变化，请刷新后重试"),
    AI_INDEX_JOB_CREATE_FAILED(68805, "知识库索引任务创建失败"),
    AI_INDEX_JOB_PROCESS_FAILED(68806, "知识库索引任务处理失败"),
    AI_INDEX_MESSAGE_INVALID(68807, "知识库索引消息不合法"),
    AI_EMBEDDING_FAILED(68808, "Embedding向量生成失败"),
    AI_VECTOR_STORE_FAILED(68809, "向量数据库操作失败"),

    AI_RETRIEVAL_QUERY_INVALID(68901, "知识库召回查询参数不合法"),
    AI_RETRIEVAL_FAILED(68902, "知识库召回失败"),
    AI_RETRIEVAL_LOG_SAVE_FAILED(68903, "知识库召回日志保存失败"),

    // =========================================================
    // P13 AI 客服、RAG、Tool Calling 与人工接管：69000 - 69999
    // =========================================================

    AI_CUSTOMER_SERVICE_UNAVAILABLE(69001, "AI服务暂不可用"),
    AI_CUSTOMER_CONTENT_UNSAFE(69002, "内容未通过安全审核"),
    AI_CUSTOMER_QUOTA_EXHAUSTED(69003, "用户AI配额已用尽"),
    AI_CUSTOMER_TOOL_FAILED(69004, "工具调用失败，建议转人工"),
    AI_CUSTOMER_SESSION_NOT_FOUND(69005, "AI客服会话不存在"),
    AI_CUSTOMER_SESSION_FORBIDDEN(69006, "无权访问该AI客服会话"),
    AI_CUSTOMER_SESSION_STATUS_NOT_ALLOWED(69007, "AI客服会话状态不允许当前操作"),
    AI_CUSTOMER_MESSAGE_NOT_FOUND(69008, "AI客服消息不存在"),
    AI_CUSTOMER_MESSAGE_FORBIDDEN(69009, "无权访问该AI客服消息"),
    AI_CUSTOMER_FEEDBACK_INVALID(69010, "AI消息反馈不合法"),
    AI_HUMAN_CONVERSATION_NOT_FOUND(69011, "人工客服会话不存在"),
    AI_HUMAN_CONVERSATION_STATUS_NOT_ALLOWED(69012, "人工客服会话状态不允许当前操作"),
    AI_HUMAN_CONVERSATION_CONCURRENT_CHANGED(69013, "人工客服会话已发生变化，请刷新后重试"),
    AI_HUMAN_CONVERSATION_EXISTS(69014, "已存在未关闭的人工客服会话"),
    AI_HUMAN_TARGET_ADMIN_INVALID(69015, "目标客服管理员不合法"),
    AI_CUSTOMER_SSE_CREATE_FAILED(69016, "AI客服流式连接创建失败"),

    SYSTEM_ERROR(99999, "系统异常");

    private final Integer code;
    private final String message;
}
