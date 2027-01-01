-- P14 intelligent complaint assistant

CREATE TABLE IF NOT EXISTS `ai_complaint_analysis` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `analysis_no` varchar(64) NOT NULL COMMENT 'Analysis number',
    `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT 'School id',
    `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT 'Campus id',
    `complaint_id` bigint unsigned DEFAULT NULL COMMENT 'Formal complaint id',
    `order_id` bigint unsigned NOT NULL COMMENT 'Order id',
    `draft_owner_id` bigint unsigned DEFAULT NULL COMMENT 'Draft owner user id',
    `request_id` varchar(64) NOT NULL COMMENT 'Client request id',
    `request_hash` char(64) NOT NULL COMMENT 'Canonical request hash',
    `scene` varchar(32) NOT NULL COMMENT 'DRAFT/ADMIN/REGENERATE',
    `analysis_status` varchar(32) NOT NULL COMMENT 'PENDING/PROCESSING/SUCCESS/FAILED',
    `active_generation_key` varchar(128) DEFAULT NULL COMMENT 'Non-null while generation is active',
    `input_snapshot_json` json DEFAULT NULL COMMENT 'Masked input fact summary',
    `summary` varchar(2000) DEFAULT NULL COMMENT 'Complaint summary',
    `suggested_complaint_type` int DEFAULT NULL COMMENT 'Suggested complaint type',
    `key_issues_json` json DEFAULT NULL COMMENT 'Key issues',
    `timeline_json` json DEFAULT NULL COMMENT 'Timeline',
    `missing_evidence_json` json DEFAULT NULL COMMENT 'Missing evidence',
    `risk_signals_json` json DEFAULT NULL COMMENT 'Risk signals',
    `suggested_text` text COMMENT 'Suggested complaint text',
    `recommended_actions_json` json DEFAULT NULL COMMENT 'Whitelisted suggested actions',
    `confidence` decimal(5,4) DEFAULT NULL COMMENT 'Confidence 0..1',
    `disclaimer` varchar(500) DEFAULT NULL COMMENT 'AI disclaimer',
    `rag_sources_json` json DEFAULT NULL COMMENT 'Internal rule sources',
    `model_profile_code` varchar(64) DEFAULT NULL COMMENT 'Model profile code',
    `model_name` varchar(128) DEFAULT NULL COMMENT 'Model name',
    `input_tokens` int DEFAULT NULL COMMENT 'Input tokens',
    `output_tokens` int DEFAULT NULL COMMENT 'Output tokens',
    `latency_ms` bigint DEFAULT NULL COMMENT 'Model latency ms',
    `fail_reason` varchar(1000) DEFAULT NULL COMMENT 'Safe failure reason',
    `version_no` int NOT NULL DEFAULT 1 COMMENT 'Complaint analysis version',
    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'Create time',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT 'Update time',
    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Create user',
    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Update user',
    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Logic delete',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_complaint_analysis_no_deleted` (`analysis_no`, `deleted`),
    UNIQUE KEY `uk_ai_complaint_analysis_request_deleted` (`scene`, `request_id`, `create_user`, `deleted`),
    UNIQUE KEY `uk_ai_complaint_analysis_active_deleted` (`active_generation_key`, `deleted`),
    KEY `idx_ai_complaint_analysis_complaint_version` (`complaint_id`, `version_no`, `create_time`),
    KEY `idx_ai_complaint_analysis_owner_order` (`draft_owner_id`, `order_id`, `create_time`),
    KEY `idx_ai_complaint_analysis_scope_status` (`school_id`, `campus_id`, `analysis_status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI complaint analysis';

CREATE TABLE IF NOT EXISTS `ai_complaint_analysis_feedback` (
    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT 'Primary key',
    `school_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT 'School id',
    `campus_id` bigint unsigned NOT NULL DEFAULT 1 COMMENT 'Campus id',
    `analysis_id` bigint unsigned NOT NULL COMMENT 'Analysis id',
    `admin_id` bigint unsigned NOT NULL COMMENT 'Feedback admin id',
    `feedback_type` varchar(32) NOT NULL COMMENT 'ACCURATE/PARTIALLY_ACCURATE/INACCURATE/UNSAFE',
    `comment` varchar(1000) DEFAULT NULL COMMENT 'Feedback comment',
    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT 'Create time',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT 'Update time',
    `create_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Create user',
    `update_user` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Update user',
    `deleted` bigint unsigned NOT NULL DEFAULT 0 COMMENT 'Logic delete',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ai_complaint_feedback_admin_deleted` (`analysis_id`, `admin_id`, `deleted`),
    KEY `idx_ai_complaint_feedback_scope_time` (`school_id`, `campus_id`, `create_time`),
    CONSTRAINT `fk_ai_complaint_feedback_analysis` FOREIGN KEY (`analysis_id`) REFERENCES `ai_complaint_analysis` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI complaint analysis feedback';

INSERT INTO `admin_permission`
(`permission_code`, `permission_name`, `permission_type`, `parent_id`, `path`, `component`, `icon`, `sort_no`, `permission_status`, `remark`, `create_user`, `update_user`, `deleted`)
SELECT 'complaint:ai-analysis', '投诉AI辅助分析', 3,
       COALESCE((SELECT p.id FROM `admin_permission` p WHERE p.permission_code = 'complaint:list' AND p.deleted = 0 LIMIT 1), 0),
       NULL, NULL, NULL, 3099, 1, '生成、查询、重新生成和反馈投诉AI分析', 0, 0, 0
WHERE NOT EXISTS (
    SELECT 1 FROM `admin_permission` p
    WHERE p.permission_code = 'complaint:ai-analysis' AND p.deleted = 0
);

INSERT IGNORE INTO `admin_role_permission`
(`role_id`, `permission_id`, `create_time`, `update_time`, `create_user`, `update_user`, `deleted`)
SELECT r.id, p.id, NOW(3), NOW(3), 0, 0, 0
FROM `admin_role` r
JOIN `admin_permission` p
  ON p.permission_code = 'complaint:ai-analysis' AND p.deleted = 0
WHERE r.role_code = 'SUPER_ADMIN'
  AND r.deleted = 0
  AND NOT EXISTS (
      SELECT 1 FROM `admin_role_permission` rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id AND rp.deleted = 0
  );
