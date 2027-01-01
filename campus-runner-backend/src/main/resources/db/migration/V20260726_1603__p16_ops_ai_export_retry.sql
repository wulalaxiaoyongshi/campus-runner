-- P16 导出任务：消费重试、执行租约和 Outbox 关联。

ALTER TABLE `ai_ops_export_job`
    ADD COLUMN `outbox_event_id` bigint unsigned DEFAULT NULL
        COMMENT 'Outbox事件ID'
        AFTER `file_id`,
    ADD COLUMN `retry_count` int NOT NULL DEFAULT 0
        COMMENT '业务执行重试次数'
        AFTER `progress`,
    ADD COLUMN `max_retry_count` int NOT NULL DEFAULT 5
        COMMENT '最大业务执行重试次数'
        AFTER `retry_count`,
    ADD COLUMN `next_retry_time` datetime(3) DEFAULT NULL
        COMMENT '下一次补偿执行时间'
        AFTER `max_retry_count`,
    ADD COLUMN `processing_token` varchar(128) DEFAULT NULL
        COMMENT '导出执行租约Token'
        AFTER `next_retry_time`,
    ADD COLUMN `processing_expire_time` datetime(3) DEFAULT NULL
        COMMENT '导出执行租约过期时间'
        AFTER `processing_token`,
    ADD COLUMN `start_time` datetime(3) DEFAULT NULL
        COMMENT '最近一次开始执行时间'
        AFTER `processing_expire_time`,
    ADD KEY `idx_ai_ops_export_due`
        (`job_status`, `next_retry_time`, `processing_expire_time`, `id`),
    ADD KEY `idx_ai_ops_export_outbox`
        (`outbox_event_id`);
