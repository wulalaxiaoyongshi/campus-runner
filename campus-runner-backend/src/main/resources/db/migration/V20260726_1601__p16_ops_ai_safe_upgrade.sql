CREATE TABLE IF NOT EXISTS `ops_metric_catalog` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                    `metric_code` varchar(64) NOT NULL COMMENT '稳定指标编码',
                                                    `metric_name` varchar(128) NOT NULL COMMENT '指标名称',
                                                    `description` varchar(512) NOT NULL COMMENT '指标口径说明',
                                                    `unit` varchar(32) NOT NULL COMMENT 'COUNT/AMOUNT/PERCENT/SECONDS/MINUTES',
                                                    `executor_code` varchar(64) NOT NULL COMMENT '后端白名单执行器编码，禁止保存SQL',
                                                    `dimensions_json` json NOT NULL COMMENT '支持的维度',
                                                    `filters_json` json NOT NULL COMMENT '支持的过滤条件',
                                                    `data_freshness` varchar(64) NOT NULL COMMENT '数据新鲜度说明',
                                                    `required_permission` varchar(128) NOT NULL COMMENT '执行指标所需权限',
                                                    `max_range_days` int NOT NULL DEFAULT 90 COMMENT '最大查询时间范围',
                                                    `result_scale` int NOT NULL DEFAULT 4 COMMENT '结果小数位数',
                                                    `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '0禁用，1启用',
                                                    `sort_no` int NOT NULL DEFAULT 0 COMMENT '排序号',
                                                    `version` int NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
                                                    `remark` varchar(512) DEFAULT NULL COMMENT '备注',
                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                                                        ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '创建人',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT '更新人',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT '逻辑删除标记',
                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_ops_metric_code_deleted` (`metric_code`, `deleted`),
                                                    KEY `idx_ops_metric_enabled_sort` (`enabled`, `sort_no`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
    COMMENT='运营AI受控指标目录';

ALTER TABLE `ai_ops_query`
    ADD COLUMN `plan_json` json DEFAULT NULL
        COMMENT '模型生成且经后端白名单校验的查询计划'
        AFTER `answer_preview`,
    ADD COLUMN `model_profile_code` varchar(64) DEFAULT NULL
        COMMENT '模型配置编码'
        AFTER `tool_calls_json`,
    ADD COLUMN `model_name` varchar(128) DEFAULT NULL
        COMMENT '模型名称快照'
        AFTER `model_profile_code`,
    ADD COLUMN `prompt_version` int DEFAULT NULL
        COMMENT 'Prompt版本快照'
        AFTER `model_name`,
    ADD COLUMN `input_tokens` int DEFAULT NULL
        COMMENT '输入Token数'
        AFTER `prompt_version`,
    ADD COLUMN `output_tokens` int DEFAULT NULL
        COMMENT '输出Token数'
        AFTER `input_tokens`,
    ADD COLUMN `stream_mode` tinyint NOT NULL DEFAULT 0
        COMMENT '0非流式，1SSE流式'
        AFTER `output_tokens`,
    ADD COLUMN `processing_token` varchar(160) DEFAULT NULL
        COMMENT '查询执行租约Token'
        AFTER `stream_mode`,
    ADD COLUMN `processing_expire_time` datetime(3) DEFAULT NULL
        COMMENT '查询执行租约过期时间'
        AFTER `processing_token`,
    ADD COLUMN `trace_id` varchar(128) DEFAULT NULL
        COMMENT '链路追踪ID'
        AFTER `request_hash`,
    ADD KEY `idx_ai_ops_query_processing`
        (`status`, `processing_expire_time`, `id`),
    ADD KEY `idx_ai_ops_query_request_lookup`
        (`admin_id`, `session_id`, `request_id`, `deleted`);

ALTER TABLE `ai_ops_export_job`
    ADD COLUMN `school_id` bigint unsigned DEFAULT NULL
        COMMENT '学校数据范围快照'
        AFTER `admin_id`,
    ADD COLUMN `campus_id` bigint unsigned DEFAULT NULL
        COMMENT '校区数据范围快照'
        AFTER `school_id`,
    ADD COLUMN `idempotency_key` varchar(160) DEFAULT NULL
        COMMENT 'Idempotency-Key快照'
        AFTER `request_id`,
    ADD COLUMN `request_hash` char(64) DEFAULT NULL
        COMMENT '请求摘要'
        AFTER `idempotency_key`,
    ADD COLUMN `trace_id` varchar(128) DEFAULT NULL
        COMMENT '链路追踪ID'
        AFTER `request_hash`,
    ADD COLUMN `version` int NOT NULL DEFAULT 0
        COMMENT '乐观锁版本'
        AFTER `finish_time`,
    ADD KEY `idx_ai_ops_export_request_lookup`
        (`admin_id`, `query_id`, `request_id`, `deleted`),
    ADD KEY `idx_ai_ops_export_scope_time`
        (`school_id`, `campus_id`, `create_time`, `id`);

ALTER TABLE `ai_tool_call_log`
    ADD COLUMN `related_query_id` bigint unsigned DEFAULT NULL
        COMMENT '运营AI查询ID'
        AFTER `session_id`,
    ADD KEY `idx_ai_tool_call_query_time`
        (`related_query_id`, `create_time`, `id`);

ALTER TABLE `idempotent_record`
    MODIFY COLUMN `biz_type` smallint unsigned NOT NULL
        COMMENT '幂等业务类型编码';
