-- =========================================================
-- P16 Operations Data AI Assistant
-- =========================================================

CREATE TABLE IF NOT EXISTS `ai_ops_query` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `query_no` varchar(64) NOT NULL COMMENT 'Business query number',
    `session_id` bigint unsigned NOT NULL COMMENT 'AI session ID',
    `admin_id` bigint unsigned NOT NULL COMMENT 'Admin user ID',
    `school_id` bigint unsigned DEFAULT NULL COMMENT 'School scope',
    `campus_id` bigint unsigned DEFAULT NULL COMMENT 'Campus scope',
    `question` varchar(2000) NOT NULL COMMENT 'Admin question',
    `status` varchar(32) NOT NULL COMMENT 'PROCESSING/SUCCESS/FAILED/BLOCKED',
    `answer` text DEFAULT NULL COMMENT 'Analysis answer',
    `answer_preview` varchar(512) DEFAULT NULL COMMENT 'Answer preview',
    `metrics_json` json DEFAULT NULL COMMENT 'Metrics used',
    `filters_json` json DEFAULT NULL COMMENT 'Applied filters',
    `chart_spec_json` json DEFAULT NULL COMMENT 'Chart specification',
    `series_json` json DEFAULT NULL COMMENT 'Data series',
    `data_as_of` datetime(3) DEFAULT NULL COMMENT 'Data freshness timestamp',
    `confidence` decimal(5,4) DEFAULT NULL COMMENT 'Analysis confidence',
    `limitations_json` json DEFAULT NULL COMMENT 'Limitations',
    `tool_calls_json` json DEFAULT NULL COMMENT 'Tool calls summary',
    `request_id` varchar(128) NOT NULL COMMENT 'Request ID from body',
    `idempotency_key` varchar(160) NOT NULL COMMENT 'Idempotency-Key header',
    `request_hash` char(64) NOT NULL COMMENT 'Request hash',
    `latency_ms` bigint DEFAULT NULL COMMENT 'Processing duration',
    `error_code` varchar(64) DEFAULT NULL COMMENT 'Error code',
    `error_message` varchar(512) DEFAULT NULL COMMENT 'Error message',
    `version` int NOT NULL DEFAULT 0 COMMENT 'Optimistic lock version',
    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'Create time',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT 'Update time',
    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Create user',
    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Update user',
    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Logic delete marker',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_ops_query_no_deleted` (`query_no`, `deleted`),
    KEY `idx_ai_ops_query_session_time` (`session_id`, `create_time`),
    KEY `idx_ai_ops_query_admin_time` (`admin_id`, `create_time`),
    KEY `idx_ai_ops_query_status_time` (`status`, `create_time`),
    KEY `idx_ai_ops_query_scope_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Operations AI query result';

CREATE TABLE IF NOT EXISTS `ai_ops_query_feedback` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `query_id` bigint unsigned NOT NULL COMMENT 'Operations AI query ID',
    `admin_id` bigint unsigned NOT NULL COMMENT 'Admin user ID',
    `feedback_type` varchar(64) NOT NULL COMMENT 'HELPFUL/NOT_HELPFUL/INCORRECT_DATA/WRONG_INTERPRETATION',
    `comment` varchar(1000) DEFAULT NULL COMMENT 'Feedback comment',
    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'Create time',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT 'Update time',
    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Create user',
    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Update user',
    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Logic delete marker',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_ops_feedback_query_admin_deleted` (`query_id`, `admin_id`, `deleted`),
    KEY `idx_ai_ops_feedback_admin_time` (`admin_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Operations AI query feedback';

CREATE TABLE IF NOT EXISTS `ai_ops_export_job` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `job_no` varchar(64) NOT NULL COMMENT 'Export job number',
    `query_id` bigint unsigned NOT NULL COMMENT 'Operations AI query ID',
    `admin_id` bigint unsigned NOT NULL COMMENT 'Admin user ID',
    `request_id` varchar(128) NOT NULL COMMENT 'Request ID',
    `format` varchar(16) NOT NULL COMMENT 'CSV/XLSX/PDF',
    `include_chart` tinyint NOT NULL DEFAULT 0 COMMENT 'Include chart flag',
    `job_status` varchar(32) NOT NULL COMMENT 'PENDING/PROCESSING/SUCCESS/FAILED/CANCELLED',
    `progress` int NOT NULL DEFAULT 0 COMMENT 'Progress 0-100',
    `file_id` bigint unsigned DEFAULT NULL COMMENT 'Export file ID',
    `error_code` varchar(64) DEFAULT NULL COMMENT 'Error code',
    `error_message` varchar(512) DEFAULT NULL COMMENT 'Error message',
    `finish_time` datetime(3) DEFAULT NULL COMMENT 'Finish time',
    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'Create time',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT 'Update time',
    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Create user',
    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Update user',
    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Logic delete marker',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_ops_export_job_no_deleted` (`job_no`, `deleted`),
    KEY `idx_ai_ops_export_query_time` (`query_id`, `create_time`),
    KEY `idx_ai_ops_export_admin_time` (`admin_id`, `create_time`),
    KEY `idx_ai_ops_export_status_time` (`job_status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Operations AI export job';

-- =========================================================
-- P16 admin permissions
-- =========================================================

INSERT INTO `admin_permission`
(`permission_code`, `permission_name`, `permission_type`, `parent_id`, `path`, `component`, `icon`, `sort_no`, `permission_status`, `remark`, `create_user`, `update_user`, `deleted`)
SELECT 'ai-operations:query', '运营AI查询', 3,
       COALESCE((SELECT p.id FROM `admin_permission` p WHERE p.permission_code = 'ai:manage' AND p.deleted = 0 LIMIT 1), 0),
       NULL, NULL, NULL, 12101, 1, '查询运营AI指标目录、会话、历史和结果', 0, 0, 0
WHERE NOT EXISTS (
    SELECT 1 FROM `admin_permission` p
    WHERE p.permission_code = 'ai-operations:query' AND p.deleted = 0
);

INSERT INTO `admin_permission`
(`permission_code`, `permission_name`, `permission_type`, `parent_id`, `path`, `component`, `icon`, `sort_no`, `permission_status`, `remark`, `create_user`, `update_user`, `deleted`)
SELECT 'ai-operations:execute', '运营AI执行查询', 3,
       COALESCE((SELECT p.id FROM `admin_permission` p WHERE p.permission_code = 'ai:manage' AND p.deleted = 0 LIMIT 1), 0),
       NULL, NULL, NULL, 12102, 1, '执行运营AI普通查询和流式查询', 0, 0, 0
WHERE NOT EXISTS (
    SELECT 1 FROM `admin_permission` p
    WHERE p.permission_code = 'ai-operations:execute' AND p.deleted = 0
);

INSERT INTO `admin_permission`
(`permission_code`, `permission_name`, `permission_type`, `parent_id`, `path`, `component`, `icon`, `sort_no`, `permission_status`, `remark`, `create_user`, `update_user`, `deleted`)
SELECT 'ai-operations:export', '运营AI导出', 3,
       COALESCE((SELECT p.id FROM `admin_permission` p WHERE p.permission_code = 'ai:manage' AND p.deleted = 0 LIMIT 1), 0),
       NULL, NULL, NULL, 12103, 1, '提交运营AI查询结果导出任务', 0, 0, 0
WHERE NOT EXISTS (
    SELECT 1 FROM `admin_permission` p
    WHERE p.permission_code = 'ai-operations:export' AND p.deleted = 0
);

INSERT IGNORE INTO `admin_role_permission`
(`role_id`, `permission_id`, `create_time`, `update_time`, `create_user`, `update_user`, `deleted`)
SELECT r.id, p.id, NOW(3), NOW(3), 0, 0, 0
FROM `admin_role` r
JOIN `admin_permission` p
  ON p.permission_code IN ('ai-operations:query', 'ai-operations:execute', 'ai-operations:export')
 AND p.deleted = 0
WHERE r.role_code = 'SUPER_ADMIN'
  AND r.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM `admin_role_permission` rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id AND rp.deleted = 0
  );
