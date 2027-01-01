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
    AFTER_SALES_ADMIN_CLOSE(34, "关闭售后案件"),
    REALTIME_WS_TICKET_CREATE(40, "签发WebSocket凭证"),
    REALTIME_MESSAGE_SEND(41, "发送实时消息"),
    REALTIME_MESSAGE_RECALL(42, "撤回实时消息"),
    REALTIME_MESSAGE_READ(43, "会话消息已读"),
    RUNNER_LOCATION_REPORT(44, "跑腿员位置上报"),
    REALTIME_PRESENCE_UPDATE(45, "在线状态更新"),
    REALTIME_ADMIN_MODERATION(46, "实时会话后台处置"),

    PRICING_RULE_CREATE(50, "新增定价规则"),
    PRICING_RULE_ADMIN_OPERATION(51, "定价规则后台操作"),
    PRICING_SIMULATION(52, "模拟计算订单价格"),
    PRICE_QUOTE_CREATE(53, "创建价格报价"),
    PRICE_QUOTE_REFRESH(54, "刷新价格报价"),

    // =========================================================
// P07 ETA 配送时间预测
// =========================================================

    ETA_CONFIG_UPDATE(60, "修改ETA配置"),
    ETA_PRE_ORDER_ESTIMATE(61, "下单前估算ETA"),
    ETA_BACKTEST_START(62, "启动ETA回测任务"),
    ETA_ORDER_RECALCULATE(63, "订单ETA重新计算"),

    // =========================================================
// P08 智能派单与订单推荐
// =========================================================

    DISPATCH_CONFIG_UPDATE(70, "修改智能派单配置"),
    DISPATCH_AUTO_START(71, "启动订单自动派单"),
    DISPATCH_MANUAL_ASSIGN(72, "人工分派订单"),
    DISPATCH_TASK_RETRY(73, "重试失败派单任务"),
    DISPATCH_RECOMMENDATION_FEEDBACK(74, "反馈订单推荐行为"),


    // =========================================================
    // P09 异常交易与风控
    // =========================================================

    RISK_BLACKLIST_ADD(80, "新增风险名单"),
    RISK_BLACKLIST_REMOVE(81, "移除风险名单"),
    RISK_CASE_ASSIGN(82, "分派风控案件"),
    RISK_CASE_HANDLE(83, "处理风控案件"),
    RISK_RULE_CREATE(84, "新增风控规则"),
    RISK_RULE_UPDATE(85, "修改风控规则"),
    RISK_RULE_DELETE(86, "删除风控规则"),
    RISK_APPEAL_CREATE(87, "提交风控申诉"),
    RISK_DEVICE_CONTEXT_REPORT(88, "上报设备上下文"),

    // =========================================================
    // P09 OCR 识别任务
    // =========================================================

    OCR_JOB_CREATE(90, "创建OCR任务"),
    OCR_JOB_RETRY(91, "重试失败OCR任务"),
    OCR_MANUAL_REVIEW(92, "人工复核OCR结果"),
    OCR_REPROCESS(93, "后台重新执行OCR任务"),
    // =========================================================
    // P11 AI 模型配置、Prompt 与 Tool Calling 基座
    // =========================================================

    AI_MODEL_CONFIG_UPDATE(100, "修改AI模型配置"),
    AI_TOOL_CONFIG_UPDATE(101, "修改AI工具启用配置"),

    // =========================================================
    // P12 AI 知识库、RAG 与向量索引
    // =========================================================

    AI_KNOWLEDGE_DOCUMENT_CREATE(110, "新增知识文档草稿"),
    AI_KNOWLEDGE_DOCUMENT_UPDATE(111, "修改知识文档并生成新版本"),
    AI_KNOWLEDGE_DOCUMENT_DELETE(112, "删除未发布知识文档"),
    AI_KNOWLEDGE_DOCUMENT_PUBLISH(113, "发布知识文档"),
    AI_KNOWLEDGE_DOCUMENT_OFFLINE(114, "下线知识文档"),
    AI_KNOWLEDGE_DOCUMENT_REINDEX(115, "重新切片并建立向量索引"),
    AI_KNOWLEDGE_RETRIEVAL_TEST(116, "测试知识库召回效果"),
    AI_KNOWLEDGE_INDEX_CONSUME(117, "消费知识库索引任务"),

    // =========================================================
    // P13 AI 客服、RAG 与人工接管
    // =========================================================

    AI_CUSTOMER_CHAT(120, "AI客服普通对话"),
    AI_CUSTOMER_CHAT_STREAM(121, "AI客服流式对话"),
    AI_CUSTOMER_HANDOFF(122, "AI客服转人工"),
    AI_HUMAN_TAKEOVER(123, "人工客服接管"),
    AI_HUMAN_REPLY(124, "人工客服回复"),
    AI_HUMAN_TRANSFER(125, "人工客服转派"),
    AI_HUMAN_CLOSE(126, "人工客服关闭会话"),

    AI_COMPLAINT_DRAFT_ANALYZE(130, "AI整理投诉草稿"),
    AI_COMPLAINT_ANALYSIS_GENERATE(131, "生成投诉AI分析"),
    AI_COMPLAINT_ANALYSIS_REGENERATE(132, "重新生成投诉AI分析"),

    AI_ORDER_DRAFT_PARSE(140, "解析自然语言下单"),
    AI_ORDER_DRAFT_CLARIFY(141, "澄清自然语言下单草稿"),
    AI_ORDER_DRAFT_QUOTE(142, "智能下单草稿报价"),
    AI_ORDER_DRAFT_CONFIRM(143, "确认智能下单草稿"),

    AI_OPS_QUERY(150, "Operations AI query"),
    AI_OPS_STREAM_QUERY(151, "Operations AI streaming query"),
    AI_OPS_EXPORT(152, "Operations AI export");
    private final Integer code;
    private final String desc;
}
