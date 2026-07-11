-- =========================================================
-- P11 AI 模型配置、Prompt 与 Tool Calling 基座
-- =========================================================
--
-- 本脚本创建：
-- 1. ai_model_config       AI 模型配置
-- 2. ai_prompt_template    Prompt 模板
-- 3. ai_tool_definition    AI 工具白名单
-- 4. ai_tool_call_log      AI 工具调用日志
-- 5. ai_session            AI 会话基础表，给后续 P13-P16 复用
--
-- 注意：
-- 1. secret_ref 只保存密钥引用名，不保存真实 API Key。
-- 2. JSON 字段只保存结构化配置，不允许存 JavaScript、SQL、SpEL 后直接执行。
-- 3. 工具调用日志只保存脱敏后的 input/result。
-- =========================================================


-- =========================================================
-- 1. AI 模型配置表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_model_config` (
                                                 `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                 `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                 `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                 `profile_code` varchar(64) NOT NULL COMMENT '模型配置编码，如 customer_service、complaint_analysis',
                                                 `profile_name` varchar(128) NOT NULL COMMENT '模型配置名称',

                                                 `provider` varchar(64) NOT NULL COMMENT '模型供应商：OPENAI、DEEPSEEK、QWEN、DOUBAO、LOCAL',
                                                 `chat_model` varchar(128) NOT NULL COMMENT '聊天模型名称',
                                                 `embedding_model` varchar(128) DEFAULT NULL COMMENT 'Embedding模型名称',

                                                 `temperature` decimal(4,2) NOT NULL DEFAULT 0.30 COMMENT '温度参数，0-2',
                                                 `max_tokens` int NOT NULL DEFAULT 2000 COMMENT '最大输出Token数',
                                                 `timeout_seconds` int NOT NULL DEFAULT 30 COMMENT '模型调用超时时间，单位秒',

                                                 `daily_quota` int NOT NULL DEFAULT 10000 COMMENT '每日调用额度，第一版用于配置展示',
                                                 `monthly_quota` int NOT NULL DEFAULT 300000 COMMENT '每月调用额度，第一版用于配置展示',

                                                 `enabled` tinyint NOT NULL DEFAULT 0 COMMENT '是否启用：0否，1是',

                                                 `secret_ref` varchar(128) NOT NULL COMMENT '密钥引用名，不保存真实密钥，如 OPENAI_API_KEY',
                                                 `remark` varchar(512) DEFAULT NULL COMMENT '备注',

                                                 `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                                 `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                 `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                 `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                 `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                 `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，删除后写时间戳或ID',

                                                 PRIMARY KEY (`id`),
                                                 UNIQUE KEY `uk_ai_model_profile_deleted` (`profile_code`, `deleted`),
                                                 KEY `idx_ai_model_enabled` (`enabled`),
                                                 KEY `idx_ai_model_provider` (`provider`),
                                                 KEY `idx_ai_model_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI模型配置表';


-- =========================================================
-- 2. AI Prompt 模板表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_prompt_template` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                    `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                    `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                    `template_code` varchar(64) NOT NULL COMMENT '模板编码',
                                                    `scene` varchar(64) NOT NULL COMMENT '使用场景：CUSTOMER_SERVICE、RAG_QA、COMPLAINT_ANALYSIS、ORDER_DRAFT、OPS_ASSISTANT',
                                                    `template_name` varchar(128) NOT NULL COMMENT '模板名称',

                                                    `system_prompt` text NOT NULL COMMENT '系统提示词',
                                                    `version_no` int NOT NULL DEFAULT 1 COMMENT '模板版本号',
                                                    `prompt_status` tinyint NOT NULL DEFAULT 1 COMMENT '模板状态：0草稿，1已发布，2已下线',

                                                    `content_hash` varchar(64) NOT NULL COMMENT '模板内容SHA-256摘要',
                                                    `remark` varchar(512) DEFAULT NULL COMMENT '备注',

                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_ai_prompt_code_version_deleted` (`template_code`, `version_no`, `deleted`),
                                                    KEY `idx_ai_prompt_scene_status` (`scene`, `prompt_status`),
                                                    KEY `idx_ai_prompt_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI Prompt模板表';


-- =========================================================
-- 3. AI 工具白名单表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_tool_definition` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                    `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                    `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                    `tool_name` varchar(128) NOT NULL COMMENT '工具名称，必须和后端工具实现名称一致',
                                                    `tool_desc` varchar(512) NOT NULL COMMENT '工具描述',

                                                    `input_schema_json` json NOT NULL COMMENT '工具入参JSON Schema',
                                                    `risk_level` tinyint NOT NULL DEFAULT 1 COMMENT '工具风险等级：1低风险，2中风险，3高风险，4严重风险',

                                                    `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '是否启用：0否，1是',
                                                    `timeout_seconds` int NOT NULL DEFAULT 10 COMMENT '工具调用超时时间，单位秒',
                                                    `rate_limit_per_minute` int NOT NULL DEFAULT 60 COMMENT '每分钟限流次数',

                                                    `remark` varchar(512) DEFAULT NULL COMMENT '备注',
                                                    `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_ai_tool_name_deleted` (`tool_name`, `deleted`),
                                                    KEY `idx_ai_tool_enabled` (`enabled`),
                                                    KEY `idx_ai_tool_risk_level` (`risk_level`),
                                                    KEY `idx_ai_tool_school_campus` (`school_id`, `campus_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI工具白名单表';


-- =========================================================
-- 4. AI 工具调用日志表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_tool_call_log` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                  `tool_call_id` varchar(128) NOT NULL COMMENT '工具调用ID',
                                                  `session_id` bigint unsigned DEFAULT NULL COMMENT 'AI会话ID',
                                                  `message_id` bigint unsigned DEFAULT NULL COMMENT 'AI消息ID，后续P13使用',

                                                  `user_id` bigint unsigned DEFAULT NULL COMMENT '小程序用户ID',
                                                  `admin_id` bigint unsigned DEFAULT NULL COMMENT '后台管理员ID',
                                                  `scene` varchar(64) DEFAULT NULL COMMENT 'AI场景',

                                                  `tool_name` varchar(128) NOT NULL COMMENT '工具名称',
                                                  `input_json_masked` json DEFAULT NULL COMMENT '脱敏后的工具入参',
                                                  `result_json_masked` json DEFAULT NULL COMMENT '脱敏后的工具结果',

                                                  `call_status` tinyint NOT NULL DEFAULT 0 COMMENT '调用状态：0处理中，1成功，2失败，3超时，4拒绝',
                                                  `duration_ms` bigint DEFAULT NULL COMMENT '调用耗时，毫秒',

                                                  `error_code` varchar(64) DEFAULT NULL COMMENT '错误码',
                                                  `error_message` varchar(512) DEFAULT NULL COMMENT '错误信息',
                                                  `trace_id` varchar(128) DEFAULT NULL COMMENT '链路追踪ID',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                                  PRIMARY KEY (`id`),
                                                  UNIQUE KEY `uk_ai_tool_call_id_deleted` (`tool_call_id`, `deleted`),
                                                  KEY `idx_ai_tool_call_tool_time` (`tool_name`, `create_time`),
                                                  KEY `idx_ai_tool_call_status_time` (`call_status`, `create_time`),
                                                  KEY `idx_ai_tool_call_session_time` (`session_id`, `create_time`),
                                                  KEY `idx_ai_tool_call_user_time` (`user_id`, `create_time`),
                                                  KEY `idx_ai_tool_call_trace_id` (`trace_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI工具调用日志表';


-- =========================================================
-- 5. AI 会话基础表
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_session` (
                                            `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                            `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '学校ID',
                                            `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT '校区ID',

                                            `session_no` varchar(64) NOT NULL COMMENT 'AI会话编号',
                                            `user_id` bigint unsigned DEFAULT NULL COMMENT '小程序用户ID',
                                            `admin_id` bigint unsigned DEFAULT NULL COMMENT '后台管理员ID',

                                            `scene` varchar(64) NOT NULL COMMENT 'AI场景',
                                            `related_order_id` bigint unsigned DEFAULT NULL COMMENT '关联订单ID',
                                            `session_status` tinyint NOT NULL DEFAULT 1 COMMENT '会话状态：1进行中，2已关闭，3已归档',

                                            `title` varchar(128) DEFAULT NULL COMMENT '会话标题',
                                            `model_profile` varchar(64) NOT NULL COMMENT '使用的模型配置编码',

                                            `human_status` tinyint NOT NULL DEFAULT 0 COMMENT '人工接管状态：0未接管，1等待人工，2人工处理中，3已关闭',
                                            `last_message_id` bigint unsigned DEFAULT NULL COMMENT '最后一条消息ID',
                                            `last_message_time` datetime(3) DEFAULT NULL COMMENT '最后消息时间',

                                            `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                            `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                            `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                            `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人ID',
                                            `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人ID',
                                            `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                            PRIMARY KEY (`id`),
                                            UNIQUE KEY `uk_ai_session_no_deleted` (`session_no`, `deleted`),
                                            KEY `idx_ai_session_user_time` (`user_id`, `create_time`),
                                            KEY `idx_ai_session_admin_time` (`admin_id`, `create_time`),
                                            KEY `idx_ai_session_scene_status` (`scene`, `session_status`),
                                            KEY `idx_ai_session_model_profile` (`model_profile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI会话基础表';


-- =========================================================
-- 6. 初始化 AI 模型配置
-- 默认 enabled = 0，避免没有真实 Key 时误调用模型。
-- 后台改好 secret_ref 和配置后再启用。
-- =========================================================

INSERT INTO `ai_model_config`
(
    `school_id`,
    `campus_id`,
    `profile_code`,
    `profile_name`,
    `provider`,
    `chat_model`,
    `embedding_model`,
    `temperature`,
    `max_tokens`,
    `timeout_seconds`,
    `daily_quota`,
    `monthly_quota`,
    `enabled`,
    `secret_ref`,
    `remark`,
    `version`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (1, 1, 'customer_service', 'AI客服模型配置', 'OPENAI', 'gpt-4o-mini', 'text-embedding-3-small', 0.30, 2000, 30, 10000, 300000, 0, 'OPENAI_API_KEY', 'P13 AI客服默认配置', 0, 0, 0, 0),
    (1, 1, 'rag_qa', 'RAG知识库问答模型配置', 'OPENAI', 'gpt-4o-mini', 'text-embedding-3-small', 0.20, 2000, 30, 10000, 300000, 0, 'OPENAI_API_KEY', 'P12/P13 RAG默认配置', 0, 0, 0, 0),
    (1, 1, 'complaint_analysis', '投诉AI分析模型配置', 'OPENAI', 'gpt-4o-mini', 'text-embedding-3-small', 0.20, 3000, 45, 5000, 150000, 0, 'OPENAI_API_KEY', 'P14 投诉助手默认配置', 0, 0, 0, 0),
    (1, 1, 'order_draft', '自然语言下单模型配置', 'OPENAI', 'gpt-4o-mini', 'text-embedding-3-small', 0.10, 2000, 30, 5000, 150000, 0, 'OPENAI_API_KEY', 'P15 自然语言下单默认配置', 0, 0, 0, 0),
    (1, 1, 'ops_assistant', '运营数据AI助手模型配置', 'OPENAI', 'gpt-4o-mini', 'text-embedding-3-small', 0.20, 4000, 60, 3000, 90000, 0, 'OPENAI_API_KEY', 'P16 运营AI默认配置', 0, 0, 0, 0)
ON DUPLICATE KEY UPDATE
                     `profile_name` = VALUES(`profile_name`),
                     `provider` = VALUES(`provider`),
                     `chat_model` = VALUES(`chat_model`),
                     `embedding_model` = VALUES(`embedding_model`),
                     `update_time` = CURRENT_TIMESTAMP(3);


-- =========================================================
-- 7. 初始化 Prompt 模板
-- content_hash 这里先放占位 hash，后续代码层不依赖它。
-- =========================================================

INSERT INTO `ai_prompt_template`
(
    `school_id`,
    `campus_id`,
    `template_code`,
    `scene`,
    `template_name`,
    `system_prompt`,
    `version_no`,
    `prompt_status`,
    `content_hash`,
    `remark`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (1, 1, 'customer_service_default', 'CUSTOMER_SERVICE', 'AI客服默认Prompt',
     '你是校园跑腿平台的客服助手。回答必须基于平台规则和可用工具结果。不能编造订单、退款、投诉结果。涉及退款、处罚、封禁、订单状态变更时，只能给出建议或引导人工处理。',
     1, 1, 'seed_customer_service_default', 'P13默认Prompt', 0, 0, 0),

    (1, 1, 'rag_qa_default', 'RAG_QA', '知识库问答默认Prompt',
     '你是校园跑腿平台的知识库问答助手。优先依据检索到的知识片段回答。无法从知识库确认时，应明确说明无法确认，不要编造。',
     1, 1, 'seed_rag_qa_default', 'P12/P13默认Prompt', 0, 0, 0),

    (1, 1, 'complaint_analysis_default', 'COMPLAINT_ANALYSIS', '投诉分析默认Prompt',
     '你是校园跑腿平台的投诉分析助手。你的任务是整理事实、生成时间线、指出证据缺口和给出处理建议。你不能直接裁决投诉，也不能直接执行退款或处罚。',
     1, 1, 'seed_complaint_analysis_default', 'P14默认Prompt', 0, 0, 0),

    (1, 1, 'order_draft_default', 'ORDER_DRAFT', '自然语言下单默认Prompt',
     '你是校园跑腿平台的智能下单助手。你需要从用户自然语言中提取订单字段。缺少必要字段时必须追问，不能擅自补全地点、电话、金额。',
     1, 1, 'seed_order_draft_default', 'P15默认Prompt', 0, 0, 0),

    (1, 1, 'ops_assistant_default', 'OPS_ASSISTANT', '运营助手默认Prompt',
     '你是校园跑腿平台的运营数据分析助手。只能基于系统允许的指标语义层和工具结果回答。不能生成或执行任意SQL。',
     1, 1, 'seed_ops_assistant_default', 'P16默认Prompt', 0, 0, 0)
ON DUPLICATE KEY UPDATE
                     `template_name` = VALUES(`template_name`),
                     `system_prompt` = VALUES(`system_prompt`),
                     `prompt_status` = VALUES(`prompt_status`),
                     `update_time` = CURRENT_TIMESTAMP(3);


-- =========================================================
-- 8. 初始化 AI 工具白名单
-- 第一版默认只启用只读低风险工具。
-- =========================================================

INSERT INTO `ai_tool_definition`
(
    `school_id`,
    `campus_id`,
    `tool_name`,
    `tool_desc`,
    `input_schema_json`,
    `risk_level`,
    `enabled`,
    `timeout_seconds`,
    `rate_limit_per_minute`,
    `remark`,
    `version`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (
        1,
        1,
        'query_order_detail',
        '查询订单详情，只读工具',
        JSON_OBJECT(
                'type', 'object',
                'properties', JSON_OBJECT(
                        'orderId', JSON_OBJECT('type', 'integer', 'description', '订单ID'),
                        'orderNo', JSON_OBJECT('type', 'string', 'description', '订单编号')
                              ),
                'required', JSON_ARRAY()
        ),
        1,
        1,
        10,
        60,
        'AI客服可用，只读查询',
        0,
        0,
        0,
        0
    ),
    (
        1,
        1,
        'query_refund_detail',
        '查询退款详情，只读工具',
        JSON_OBJECT(
                'type', 'object',
                'properties', JSON_OBJECT(
                        'refundId', JSON_OBJECT('type', 'integer', 'description', '退款ID'),
                        'orderNo', JSON_OBJECT('type', 'string', 'description', '订单编号')
                              ),
                'required', JSON_ARRAY()
        ),
        1,
        1,
        10,
        60,
        'AI客服可用，只读查询',
        0,
        0,
        0,
        0
    ),
    (
        1,
        1,
        'query_complaint_progress',
        '查询投诉处理进度，只读工具',
        JSON_OBJECT(
                'type', 'object',
                'properties', JSON_OBJECT(
                        'complaintId', JSON_OBJECT('type', 'integer', 'description', '投诉ID'),
                        'orderNo', JSON_OBJECT('type', 'string', 'description', '订单编号')
                              ),
                'required', JSON_ARRAY()
        ),
        1,
        1,
        10,
        60,
        'AI客服可用，只读查询',
        0,
        0,
        0,
        0
    ),
    (
        1,
        1,
        'quote_order_price',
        '根据订单草稿计算价格报价，中风险工具',
        JSON_OBJECT(
                'type', 'object',
                'properties', JSON_OBJECT(
                        'pickupLocationId', JSON_OBJECT('type', 'integer', 'description', '取件地点ID'),
                        'deliveryLocationId', JSON_OBJECT('type', 'integer', 'description', '送达地点ID'),
                        'categoryId', JSON_OBJECT('type', 'integer', 'description', '订单分类ID')
                              ),
                'required', JSON_ARRAY('pickupLocationId', 'deliveryLocationId', 'categoryId')
        ),
        2,
        0,
        15,
        30,
        'P15 使用，默认关闭，确认后再启用',
        0,
        0,
        0,
        0
    ),
    (
        1,
        1,
        'create_after_sales_case',
        '创建售后案件，高风险工具',
        JSON_OBJECT(
                'type', 'object',
                'properties', JSON_OBJECT(
                        'orderId', JSON_OBJECT('type', 'integer', 'description', '订单ID'),
                        'reason', JSON_OBJECT('type', 'string', 'description', '售后原因')
                              ),
                'required', JSON_ARRAY('orderId', 'reason')
        ),
        3,
        0,
        15,
        10,
        '高风险工具，第一版默认关闭，只允许人工确认后执行',
        0,
        0,
        0,
        0
    )
ON DUPLICATE KEY UPDATE
                     `tool_desc` = VALUES(`tool_desc`),
                     `input_schema_json` = VALUES(`input_schema_json`),
                     `risk_level` = VALUES(`risk_level`),
                     `update_time` = CURRENT_TIMESTAMP(3);