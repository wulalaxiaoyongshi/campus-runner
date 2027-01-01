package com.campus.runner.common.auth;

/**
 * 权限码常量。
 *
 * 作用：
 * 1. 统一维护管理端和小程序端权限码。
 * 2. 避免业务代码中散落魔法字符串。
 * 3. 管理端权限码必须和 admin_permission.permission_code 保持一致。
 */
public final class PermissionCodeConstant {

    private PermissionCodeConstant() {
    }

    /**
     * 超级管理员通配权限。
     *
     * Sa-Token 看到 * 时，表示拥有全部权限。
     */
    public static final String ALL = "*";

    /**
     * 管理端权限码。
     *
     * 这些权限码要写入你的 admin_permission.permission_code 字段。
     */
    public static final class Admin {
        //私有构造器，这是一个只用来装常量的纯工具类，禁止任何人 new 出它的对象
        private Admin() {
        }

        public static final String DASHBOARD_VIEW = "dashboard:view";

        public static final String USER_LIST = "user:list";
        public static final String USER_DETAIL = "user:detail";
        public static final String USER_DISABLE = "user:disable";

        public static final String RUNNER_LIST = "runner:list";
        public static final String RUNNER_AUDIT = "runner:audit";
        public static final String RUNNER_FREEZE = "runner:freeze";

        public static final String ORDER_LIST = "order:list";
        public static final String ORDER_DETAIL = "order:detail";
        public static final String ORDER_INTERVENE = "order:intervene";
        /**
         * 订单状态日志查看。
         */
        public static final String ORDER_STATUS_LOG = "order:status-log";

        /**
         * 管理员强制取消订单。
         */
        public static final String ORDER_FORCE_CANCEL = "order:force-cancel";

        /**
         * 管理员强制完成订单。
         */
        public static final String ORDER_FORCE_COMPLETE = "order:force-complete";

        /**
         * 管理员关闭订单。
         */
        public static final String ORDER_CLOSE = "order:close";

        public static final String CATEGORY_MANAGE = "category:manage";
        public static final String NOTICE_MANAGE = "notice:manage";
        public static final String COMPLAINT_HANDLE = "complaint:handle";
        /**
         * 投诉列表。
         */
        public static final String COMPLAINT_LIST =
                "complaint:list";

        /**
         * 投诉详情。
         */
        public static final String COMPLAINT_DETAIL =
                "complaint:detail";

        public static final String WALLET_LIST = "wallet:list";
        public static final String WALLET_FLOW_LIST = "wallet-flow:list";

        public static final String WITHDRAW_LIST = "withdraw:list";
        public static final String WITHDRAW_AUDIT = "withdraw:audit";
        public static final String WITHDRAW_DETAIL = "withdraw:detail";
        public static final String SYSTEM_CONFIG_MANAGE = "system-config:manage";

        /**
         * 清理管理员权限缓存的权限。
         *
         * 后面 AdminPermissionController 会用到。
         */
        public static final String PERMISSION_CACHE_CLEAR = "permission:cache:clear";

        /**
         * Admin RBAC：后台管理员、角色、权限管理。
         *
         * 注意：
         * 这些权限码必须和 admin_permission.permission_code 完全一致。
         */
        public static final String ADMIN_LIST = "admin:list";
        public static final String ADMIN_CREATE = "admin:create";
        public static final String ADMIN_STATUS = "admin:status";
        public static final String ADMIN_ROLE_UPDATE = "admin:role:update";

        public static final String ROLE_LIST = "role:list";
        public static final String ROLE_CREATE = "role:create";

        public static final String PERMISSION_LIST = "permission:list";

        public static final String ROLE_PERMISSION_UPDATE = "role:permission:update";

        /**
         * 后台文件列表。
         *
         * 对应接口：
         * GET /admin-api/v1/files
         */
        public static final String FILE_LIST = "file:list";

        /**
         * 后台文件预览。
         *
         * 对应接口：
         * GET /admin-api/v1/files/{fileId}/preview
         */
        public static final String FILE_PREVIEW = "file:preview";

        /**
         * 学校列表。
         *
         * 对应接口：
         * GET /admin-api/v1/schools
         */
        public static final String SCHOOL_LIST = "school:list";

        /**
         * 修改学校。
         *
         * 对应接口：
         * PUT /admin-api/v1/schools/{schoolId}
         */
        public static final String SCHOOL_UPDATE = "school:update";

        /**
         * 校区列表。
         *
         * 对应接口：
         * GET /admin-api/v1/campuses
         */
        public static final String CAMPUS_LIST = "campus:list";

        /**
         * 修改校区。
         *
         * 对应接口：
         * PUT /admin-api/v1/campuses/{campusId}
         */
        public static final String CAMPUS_UPDATE = "campus:update";
        /**
         * 分类列表。
         *
         * 对应接口：
         * GET /admin-api/v1/categories
         */
        public static final String CATEGORY_LIST = "category:list";

        /**
         * 新增分类。
         *
         * 对应接口：
         * POST /admin-api/v1/categories
         */
        public static final String CATEGORY_CREATE = "category:create";

        /**
         * 修改分类。
         *
         * 对应接口：
         * PUT /admin-api/v1/categories/{categoryId}
         */
        public static final String CATEGORY_UPDATE = "category:update";

        /**
         * 删除分类。
         *
         * 对应接口：
         * DELETE /admin-api/v1/categories/{categoryId}
         */
        public static final String CATEGORY_DELETE = "category:delete";

        /**
         * 启用或禁用分类。
         *
         * 对应接口：
         * PATCH /admin-api/v1/categories/{categoryId}/status
         */
        public static final String CATEGORY_STATUS = "category:status";

        /**
         * 地点列表。
         *
         * 对应接口：
         * GET /admin-api/v1/locations
         */
        public static final String LOCATION_LIST = "location:list";

        /**
         * 新增地点。
         *
         * 对应接口：
         * POST /admin-api/v1/locations
         */
        public static final String LOCATION_CREATE = "location:create";

        /**
         * 修改地点。
         *
         * 对应接口：
         * PUT /admin-api/v1/locations/{locationId}
         */
        public static final String LOCATION_UPDATE = "location:update";

        /**
         * 删除地点。
         *
         * 对应接口：
         * DELETE /admin-api/v1/locations/{locationId}
         */
        public static final String LOCATION_DELETE = "location:delete";

        /**
         * 启用或禁用地点。
         *
         * 对应接口：
         * PATCH /admin-api/v1/locations/{locationId}/status
         */
        public static final String LOCATION_STATUS = "location:status";
        /**
         * 系统配置列表。
         *
         * 对应接口：
         * GET /admin-api/v1/system-configs
         */
        public static final String SYSTEM_CONFIG_LIST = "system-config:list";

        /**
         * 系统配置详情。
         *
         * 对应接口：
         * GET /admin-api/v1/system-configs/{configKey}
         */
        public static final String SYSTEM_CONFIG_DETAIL = "system-config:detail";

        /**
         * 修改系统配置。
         *
         * 对应接口：
         * PUT /admin-api/v1/system-configs/{configKey}
         */
        public static final String SYSTEM_CONFIG_UPDATE = "system-config:update";

        /**
         * 系统配置历史。
         *
         * 对应接口：
         * GET /admin-api/v1/system-configs/{configKey}/histories
         */
        public static final String SYSTEM_CONFIG_HISTORY = "system-config:history";
        /**
         * 公告列表。
         */
        public static final String NOTICE_LIST = "notice:list";

        /**
         * 新增公告。
         */
        public static final String NOTICE_CREATE = "notice:create";

        /**
         * 修改公告。
         */
        public static final String NOTICE_UPDATE = "notice:update";

        /**
         * 删除公告。
         */
        public static final String NOTICE_DELETE = "notice:delete";

        /**
         * 发布公告。
         */
        public static final String NOTICE_PUBLISH = "notice:publish";

        /**
         * 下线公告。
         */
        public static final String NOTICE_OFFLINE = "notice:offline";

        /**
         * 跑腿员申请列表。
         */
        public static final String RUNNER_APPLICATION_LIST = "runner-application:list";

        /**
         * 跑腿员申请详情。
         */
        public static final String RUNNER_APPLICATION_DETAIL = "runner-application:detail";

        /**
         * 审核通过跑腿员申请。
         */
        public static final String RUNNER_APPLICATION_APPROVE = "runner-application:approve";

        /**
         * 审核拒绝跑腿员申请。
         */
        public static final String RUNNER_APPLICATION_REJECT = "runner-application:reject";

        /**
         * 冻结或解冻跑腿员。
         */
        public static final String RUNNER_STATUS = "runner:status";
        /**
         * 后台订单取消申请列表。
         *
         * 对应：
         * GET /admin-api/v1/order-cancel-requests
         */
        public static final String ORDER_CANCEL_REQUEST_LIST = "order-cancel-request:list";

        /**
         * 后台处理订单取消申请。
         *
         * 对应：
         * POST /admin-api/v1/order-cancel-requests/{id}/handle
         */
        public static final String ORDER_CANCEL_REQUEST_HANDLE = "order-cancel-request:handle";
        /**
         * 支付流水列表。
         *
         * 对应：
         * GET /admin-api/v1/payment-records
         */
        public static final String PAYMENT_LIST = "payment:list";

        /**
         * 退款流水列表。
         *
         * 对应：
         * GET /admin-api/v1/refund-records
         */
        public static final String REFUND_LIST = "refund:list";

        /**
         * 订单资金记录列表。
         *
         * 对应：
         * GET /admin-api/v1/order-funds
         */
        public static final String ORDER_FUND_LIST = "order-fund:list";

        /**
         * 平台收入流水列表。
         *
         * 对应：
         * GET /admin-api/v1/platform-incomes
         */
        public static final String PLATFORM_INCOME_LIST = "platform-income:list";

        /**
         * 管理员操作日志列表。
         *
         * 对应接口：
         * GET /admin-api/v1/audit-logs
         */
        public static final String AUDIT_LOG_LIST = "audit-log:list";

        /**
         * 登录日志列表。
         *
         * 对应接口：
         * GET /admin-api/v1/login-logs
         */
        public static final String LOGIN_LOG_LIST = "login-log:list";

        /**
         * 幂等记录列表。
         *
         * 对应接口：
         * GET /admin-api/v1/idempotent-records
         */
        public static final String IDEMPOTENT_RECORD_LIST = "idempotent-record:list";
        // =========================================================
        // 监控与告警
        // =========================================================

        /**
         * 监控概览查看。
         *
         * 对应接口：
         * GET /admin-api/v1/monitor/overview
         */
        public static final String MONITOR_OVERVIEW_QUERY = "monitor:overview:query";

        /**
         * 业务告警查询。
         *
         * 对应接口：
         * GET /admin-api/v1/monitor/alerts
         * GET /admin-api/v1/monitor/alerts/{alertId}
         */
        public static final String MONITOR_ALERT_QUERY = "monitor:alert:query";

        /**
         * 确认业务告警。
         *
         * 对应接口：
         * POST /admin-api/v1/monitor/alerts/{alertId}/acknowledge
         */
        public static final String MONITOR_ALERT_ACKNOWLEDGE = "monitor:alert:acknowledge";

        /**
         * 解决业务告警。
         *
         * 对应接口：
         * POST /admin-api/v1/monitor/alerts/{alertId}/resolve
         */
        public static final String MONITOR_ALERT_RESOLVE = "monitor:alert:resolve";

        // =========================================================
        // 订单超时与自动处理
        // =========================================================

        /**
         * 订单超时规则查询。
         *
         * 对应接口：
         * GET /admin-api/v1/order-timeout-rules
         */
        public static final String ORDER_TIMEOUT_RULE_QUERY = "order-timeout:rule:query";

        /**
         * 订单超时规则修改。
         *
         * 对应接口：
         * PUT /admin-api/v1/order-timeout-rules/{ruleCode}
         */
        public static final String ORDER_TIMEOUT_RULE_UPDATE = "order-timeout:rule:update";

        /**
         * 订单超时任务查询。
         *
         * 对应接口：
         * GET /admin-api/v1/order-timeout-tasks
         * GET /admin-api/v1/order-timeout-tasks/{taskId}
         */
        public static final String ORDER_TIMEOUT_TASK_QUERY = "order-timeout:task:query";

        /**
         * 订单超时任务补偿扫描。
         *
         * 对应接口：
         * POST /admin-api/v1/order-timeout-tasks/compensation-scan
         */
        public static final String ORDER_TIMEOUT_TASK_SCAN = "order-timeout:task:scan";

        /**
         * 重试订单超时任务。
         *
         * 对应接口：
         * POST /admin-api/v1/order-timeout-tasks/{taskId}/retry
         */
        public static final String ORDER_TIMEOUT_TASK_RETRY = "order-timeout:task:retry";

        /**
         * 取消订单超时任务。
         *
         * 对应接口：
         * POST /admin-api/v1/order-timeout-tasks/{taskId}/cancel
         */
        public static final String ORDER_TIMEOUT_TASK_CANCEL = "order-timeout:task:cancel";

        // =========================================================
        // P03 评价与信用体系
        // =========================================================

        /**
         * 查询信用规则。
         *
         * GET /admin-api/v1/credit/rules
         */
        public static final String CREDIT_RULE_QUERY =
                "credit:rule:query";

        /**
         * 修改信用规则。
         *
         * PUT /admin-api/v1/credit/rules/{ruleCode}
         */
        public static final String CREDIT_RULE_UPDATE =
                "credit:rule:update";

        /**
         * 查询信用流水。
         *
         * GET /admin-api/v1/credit/records
         */
        public static final String CREDIT_RECORD_QUERY =
                "credit:record:query";

        /**
         * 人工调整信用分。
         *
         * POST /admin-api/v1/credit/adjustments
         */
        public static final String CREDIT_ADJUST =
                "credit:adjust";

        /**
         * 查询评价。
         *
         * GET /admin-api/v1/reviews
         * GET /admin-api/v1/reviews/{reviewId}
         */
        public static final String REVIEW_QUERY =
                "review:query";

        /**
         * 修改评价可见性。
         *
         * PATCH /admin-api/v1/reviews/{reviewId}/visibility
         */
        public static final String REVIEW_MODERATE =
                "review:moderate";

        /**
         * 查询评价申诉。
         *
         * GET /admin-api/v1/review-appeals
         */
        public static final String REVIEW_APPEAL_QUERY =
                "review-appeal:query";

        /**
         * 处理评价申诉。
         *
         * POST /admin-api/v1/review-appeals/{appealId}/handle
         */
        public static final String REVIEW_APPEAL_HANDLE =
                "review-appeal:handle";
        // =========================================================
        // P04 统一售后与进度查询
        // =========================================================

        /**
         * 查询统一售后案件。
         *
         * 对应：
         * GET /admin-api/v1/after-sales-cases
         * GET /admin-api/v1/after-sales-cases/{caseId}
         */
        public static final String AFTER_SALES_QUERY =
                "after-sales:query";

        /**
         * 分派统一售后案件。
         *
         * 对应：
         * POST /admin-api/v1/after-sales-cases/{caseId}/assign
         */
        public static final String AFTER_SALES_ASSIGN =
                "after-sales:assign";

        /**
         * 处理统一售后案件。
         *
         * 对应：
         * POST /admin-api/v1/after-sales-cases/{caseId}/notes
         * POST /admin-api/v1/after-sales-cases/{caseId}/close
         */
        public static final String AFTER_SALES_HANDLE =
                "after-sales:handle";


        // =========================================================
// P05 实时会话、WebSocket 与位置轨迹
// =========================================================

        /**
         * 后台实时会话查询。
         *
         * 对应：
         * GET /admin-api/v1/realtime/conversations
         * GET /admin-api/v1/realtime/conversations/{conversationId}
         * GET /admin-api/v1/realtime/conversations/{conversationId}/messages
         */
        public static final String REALTIME_CONVERSATION_QUERY =
                "realtime:conversation:query";

        /**
         * 后台实时消息审计。
         *
         * 对应：
         * 后续消息隐藏、恢复、敏感消息审核等。
         */
        public static final String REALTIME_MESSAGE_AUDIT =
                "realtime:message:audit";

        /**
         * 后台实时会话处置。
         *
         * 对应：
         * POST /admin-api/v1/realtime/conversations/{conversationId}/moderation
         */
        public static final String REALTIME_CONVERSATION_MODERATE =
                "realtime:conversation:moderate";

        // =========================================================
        // P06 智能定价规则版
        // =========================================================

        /**
         * 后台定价规则查询。
         *
         * 对应：
         * GET /admin-api/v1/pricing/rules
         * GET /admin-api/v1/pricing/rules/{ruleId}
         */
        public static final String PRICING_RULE_QUERY =
                "pricing:rule:query";

        /**
         * 新增定价规则。
         *
         * 对应：
         * POST /admin-api/v1/pricing/rules
         */
        public static final String PRICING_RULE_CREATE =
                "pricing:rule:create";

        /**
         * 修改定价规则。
         *
         * 对应：
         * PUT /admin-api/v1/pricing/rules/{ruleId}
         */
        public static final String PRICING_RULE_UPDATE =
                "pricing:rule:update";

        /**
         * 删除定价规则。
         *
         * 对应：
         * DELETE /admin-api/v1/pricing/rules/{ruleId}
         */
        public static final String PRICING_RULE_DELETE =
                "pricing:rule:delete";

        /**
         * 启用或禁用定价规则。
         *
         * 对应：
         * PATCH /admin-api/v1/pricing/rules/{ruleId}/status
         */
        public static final String PRICING_RULE_STATUS =
                "pricing:rule:status";

        /**
         * 模拟计算订单价格。
         *
         * 对应：
         * POST /admin-api/v1/pricing/simulations
         */
        public static final String PRICING_SIMULATION =
                "pricing:simulation";
        /**
         * 智能定价管理菜单。
         *
         * 主要给前端菜单使用。
         */
        public static final String PRICING_MANAGE =
                "pricing:manage";


        // =========================================================
// P07 ETA 配送时间预测
// =========================================================

        /**
         * ETA 管理菜单。
         */
        public static final String ETA_MANAGE =
                "eta:manage";

        /**
         * 查询 ETA 配置。
         *
         * GET /admin-api/v1/eta/config
         */
        public static final String ETA_CONFIG_QUERY =
                "eta:config:query";

        /**
         * 修改 ETA 配置。
         *
         * PUT /admin-api/v1/eta/config
         */
        public static final String ETA_CONFIG_UPDATE =
                "eta:config:update";

        /**
         * 查询 ETA 模型指标。
         *
         * GET /admin-api/v1/eta/model-metrics
         */
        public static final String ETA_MODEL_QUERY =
                "eta:model:query";

        /**
         * 启动 ETA 回测任务。
         *
         * POST /admin-api/v1/eta/backtests
         */
        public static final String ETA_MODEL_BACKTEST =
                "eta:model:backtest";


        // =========================================================
// P08 智能派单与订单推荐
// =========================================================

        /**
         * 智能派单管理菜单。
         */
        public static final String DISPATCH_MANAGE =
                "dispatch:manage";

        /**
         * 查询智能派单配置。
         *
         * GET /admin-api/v1/dispatch/config
         */
        public static final String DISPATCH_CONFIG_QUERY =
                "dispatch:config:query";

        /**
         * 修改智能派单配置。
         *
         * PUT /admin-api/v1/dispatch/config
         */
        public static final String DISPATCH_CONFIG_UPDATE =
                "dispatch:config:update";

        /**
         * 启动订单自动派单。
         *
         * POST /admin-api/v1/dispatch/orders/{orderId}/auto-dispatch
         */
        public static final String DISPATCH_ORDER_AUTO =
                "dispatch:order:auto";

        /**
         * 计算订单候选跑腿员。
         *
         * GET /admin-api/v1/dispatch/orders/{orderId}/candidates
         */
        public static final String DISPATCH_CANDIDATE_QUERY =
                "dispatch:candidate:query";

        /**
         * 人工分派订单给跑腿员。
         *
         * POST /admin-api/v1/dispatch/orders/{orderId}/manual-assign
         */
        public static final String DISPATCH_MANUAL_ASSIGN =
                "dispatch:manual-assign";

        /**
         * 查询派单任务。
         *
         * GET /admin-api/v1/dispatch/tasks
         * GET /admin-api/v1/dispatch/tasks/{taskId}
         */
        public static final String DISPATCH_TASK_QUERY =
                "dispatch:task:query";

        /**
         * 重试失败派单任务。
         *
         * POST /admin-api/v1/dispatch/tasks/{taskId}/retry
         */
        public static final String DISPATCH_TASK_RETRY =
                "dispatch:task:retry";

        // =========================================================
// P09 异常交易与风控
// =========================================================

        /**
         * 风控管理菜单。
         */
        public static final String RISK_MANAGE =
                "risk:manage";

        /**
         * 查询风险名单。
         *
         * GET /admin-api/v1/risk/blacklists
         */
        public static final String RISK_BLACKLIST_QUERY =
                "risk:blacklist:query";

        /**
         * 新增风险名单。
         *
         * POST /admin-api/v1/risk/blacklists
         */
        public static final String RISK_BLACKLIST_ADD =
                "risk:blacklist:add";

        /**
         * 移除风险名单。
         *
         * DELETE /admin-api/v1/risk/blacklists/{blacklistId}
         */
        public static final String RISK_BLACKLIST_REMOVE =
                "risk:blacklist:remove";

        /**
         * 查询风控案件。
         *
         * GET /admin-api/v1/risk/cases
         * GET /admin-api/v1/risk/cases/{caseId}
         */
        public static final String RISK_CASE_QUERY =
                "risk:case:query";

        /**
         * 分派风控案件。
         *
         * POST /admin-api/v1/risk/cases/{caseId}/assign
         */
        public static final String RISK_CASE_ASSIGN =
                "risk:case:assign";

        /**
         * 处理风控案件。
         *
         * POST /admin-api/v1/risk/cases/{caseId}/handle
         */
        public static final String RISK_CASE_HANDLE =
                "risk:case:handle";

        /**
         * 查询风险事件。
         *
         * GET /admin-api/v1/risk/events
         * GET /admin-api/v1/risk/events/{eventId}
         */
        public static final String RISK_EVENT_QUERY =
                "risk:event:query";

        /**
         * 查询风控规则。
         *
         * GET /admin-api/v1/risk/rules
         */
        public static final String RISK_RULE_QUERY =
                "risk:rule:query";

        /**
         * 新增风控规则。
         *
         * POST /admin-api/v1/risk/rules
         */
        public static final String RISK_RULE_CREATE =
                "risk:rule:create";

        /**
         * 修改风控规则。
         *
         * PUT /admin-api/v1/risk/rules/{ruleId}
         */
        public static final String RISK_RULE_UPDATE =
                "risk:rule:update";

        /**
         * 删除未启用风控规则。
         *
         * DELETE /admin-api/v1/risk/rules/{ruleId}
         */
        public static final String RISK_RULE_DELETE =
                "risk:rule:delete";

        /**
         * 查询风控统计。
         *
         * GET /admin-api/v1/risk/statistics
         */
        public static final String RISK_STATISTICS_QUERY =
                "risk:statistics:query";

        /**
         * OCR 任务查询。
         *
         * 对应接口：
         * GET /admin-api/v1/ocr/jobs
         * GET /admin-api/v1/ocr/jobs/{jobId}
         */
        public static final String OCR_QUERY = "ocr:query";

        /**
         * OCR 人工复核。
         *
         * 对应接口：
         * POST /admin-api/v1/ocr/jobs/{jobId}/manual-review
         */
        public static final String OCR_REVIEW = "ocr:review";

        /**
         * OCR 重新执行。
         *
         * 对应接口：
         * POST /admin-api/v1/ocr/jobs/{jobId}/reprocess
         */
        public static final String OCR_REPROCESS = "ocr:reprocess";

        /**
         * OCR 统计指标。
         *
         * 对应接口：
         * GET /admin-api/v1/ocr/statistics
         */
        public static final String OCR_STATISTICS = "ocr:statistics";

        // =========================================================
        // P11 AI 模型配置、Prompt 与 Tool Calling 基座
        // =========================================================

        /**
         * AI 管理菜单。
         */
        public static final String AI_MANAGE =
                "ai:manage";

        /**
         * 查询 AI 模型配置。
         *
         * GET /admin-api/v1/ai/model-config/{profileCode}
         */
        public static final String AI_MODEL_CONFIG_QUERY =
                "ai:model-config:query";

        /**
         * 修改 AI 模型配置。
         *
         * PUT /admin-api/v1/ai/model-config/{profileCode}
         */
        public static final String AI_MODEL_CONFIG_UPDATE =
                "ai:model-config:update";

        /**
         * 查询 AI 工具白名单。
         *
         * GET /admin-api/v1/ai/tools
         */
        public static final String AI_TOOL_QUERY =
                "ai:tool:query";

        /**
         * 修改 AI 工具启用配置。
         *
         * PUT /admin-api/v1/ai/tools/{toolName}
         */
        public static final String AI_TOOL_UPDATE =
                "ai:tool:update";

        /**
         * 查询 AI 工具调用日志。
         *
         * GET /admin-api/v1/ai/tool-call-logs
         */
        public static final String AI_TOOL_CALL_LOG_QUERY =
                "ai:tool-call-log:query";

        // =========================================================
        // P12 AI 知识库、RAG 与向量索引
        // =========================================================

        /**
         * AI 知识库管理菜单。
         */
        public static final String AI_KNOWLEDGE_MANAGE =
                "ai-knowledge:manage";

        /**
         * 分页查询知识文档、查询知识文档详情。
         *
         * GET /admin-api/v1/ai/knowledge-documents
         * GET /admin-api/v1/ai/knowledge-documents/{documentId}
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_QUERY =
                "ai-knowledge:document:query";

        /**
         * 新增知识文档草稿。
         *
         * POST /admin-api/v1/ai/knowledge-documents
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_CREATE =
                "ai-knowledge:document:create";

        /**
         * 修改知识文档并生成新版本。
         *
         * PUT /admin-api/v1/ai/knowledge-documents/{documentId}
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_UPDATE =
                "ai-knowledge:document:update";

        /**
         * 删除未发布知识文档。
         *
         * DELETE /admin-api/v1/ai/knowledge-documents/{documentId}
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_DELETE =
                "ai-knowledge:document:delete";

        /**
         * 分页查询知识切片。
         *
         * GET /admin-api/v1/ai/knowledge-documents/{documentId}/chunks
         */
        public static final String AI_KNOWLEDGE_CHUNK_QUERY =
                "ai-knowledge:chunk:query";

        /**
         * 发布知识文档。
         *
         * POST /admin-api/v1/ai/knowledge-documents/{documentId}/publish
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_PUBLISH =
                "ai-knowledge:document:publish";

        /**
         * 下线知识文档。
         *
         * POST /admin-api/v1/ai/knowledge-documents/{documentId}/offline
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_OFFLINE =
                "ai-knowledge:document:offline";

        /**
         * 重新切片并建立向量索引。
         *
         * POST /admin-api/v1/ai/knowledge-documents/{documentId}/reindex
         */
        public static final String AI_KNOWLEDGE_DOCUMENT_REINDEX =
                "ai-knowledge:document:reindex";

        /**
         * 测试知识库召回效果。
         *
         * POST /admin-api/v1/ai/knowledge/retrieval-test
         */
        public static final String AI_KNOWLEDGE_RETRIEVAL_TEST =
                "ai-knowledge:retrieval:test";

        /**
         * P13 AI 客服会话查询。
         */
        public static final String AI_CUSTOMER_SERVICE_QUERY =
                "ai-customer-service:query";

        /**
         * P13 AI 客服人工处理。
         */
        public static final String AI_CUSTOMER_SERVICE_HANDLE =
                "ai-customer-service:handle";

        /**
         * P13 AI 客服转派。
         */
        public static final String AI_CUSTOMER_SERVICE_TRANSFER =
                "ai-customer-service:transfer";

        /**
         * P13 AI 客服分析与未回答问题查询。
         */
        public static final String AI_CUSTOMER_SERVICE_ANALYSIS =
                "ai-customer-service:analysis";

        /** P14 complaint AI-assisted analysis. */
        public static final String COMPLAINT_AI_ANALYSIS =
                "complaint:ai-analysis";

        /** P16 operations data AI assistant query permission. */
        public static final String AI_OPERATIONS_QUERY =
                "ai-operations:query";

        /** P16 operations data AI assistant execute permission. */
        public static final String AI_OPERATIONS_EXECUTE =
                "ai-operations:execute";

        /** P16 operations data AI assistant export permission. */
        public static final String AI_OPERATIONS_EXPORT =
                "ai-operations:export";

    }

    /**
     * 小程序端权限码。
     *
     * 第一版小程序端不走复杂 RBAC。
     * 小程序端根据 sys_user.user_status 和 runner_status 计算权限。
     */
    public static final class App {

        private App() {
        }

        /**
         * 普通登录用户基础权限。
         */
        public static final String USER_BASE = "app:user:base";

        /**
         * 发布订单权限。
         */
        public static final String ORDER_CREATE = "app:order:create";

        /**
         * 查看自己的订单权限。
         */
        public static final String ORDER_VIEW = "app:order:view";

        /**
         * 查看自己的钱包权限。
         */
        public static final String WALLET_VIEW = "app:wallet:view";

        /**
         * 跑腿员接单权限。
         */
        public static final String RUNNER_ORDER_ACCEPT = "app:runner:order:accept";

        /**
         * 跑腿员操作订单权限，例如取件、送达。
         */
        public static final String RUNNER_ORDER_OPERATE = "app:runner:order:operate";

        /**
         * 跑腿员提现权限。
         */
        public static final String RUNNER_WITHDRAW = "app:runner:withdraw";
    }
}
