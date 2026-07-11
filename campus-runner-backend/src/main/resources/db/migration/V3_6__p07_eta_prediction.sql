-- =========================================================
-- P07 ETA 规则预测版
-- 新增表：
-- 1. eta_config
-- 2. eta_prediction
-- 3. eta_backtest_job
-- 4. eta_model_metric
-- =========================================================

-- =========================================================
-- 1. ETA 配置表
-- =========================================================
CREATE TABLE IF NOT EXISTS `eta_config` (
                                            `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                            `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                            `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                            `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用：0禁用，1启用',
                                            `recalculate_interval_seconds` int NOT NULL DEFAULT '60' COMMENT 'ETA重新计算间隔秒数',
                                            `location_change_threshold_meters` int NOT NULL DEFAULT '100' COMMENT '触发重新计算的位置变化阈值，单位米',

                                            `fallback_pickup_minutes` int NOT NULL DEFAULT '15' COMMENT '兜底取件预计分钟数',
                                            `fallback_delivery_minutes_per_km` decimal(10,2) NOT NULL DEFAULT '12.00' COMMENT '兜底每公里配送分钟数',

                                            `model_mode` varchar(32) NOT NULL DEFAULT 'RULE' COMMENT '模型模式：RULE规则版，ML_MODEL机器学习模型，HYBRID混合',
                                            `active_model_version` varchar(64) NOT NULL DEFAULT 'eta-rule-v1' COMMENT '当前启用模型版本',

                                            `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                            `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                            `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                            `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                            `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                            `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，删除后写入时间戳或主键ID',

                                            PRIMARY KEY (`id`),
                                            UNIQUE KEY `uk_eta_config_campus_deleted` (`school_id`, `campus_id`, `deleted`),
                                            KEY `idx_eta_config_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ETA配置表';


-- 插入默认 ETA 配置。
-- 注意：
-- 这里使用 INSERT IGNORE，重复执行不会报错。
INSERT IGNORE INTO `eta_config`
(
    `school_id`,
    `campus_id`,
    `enabled`,
    `recalculate_interval_seconds`,
    `location_change_threshold_meters`,
    `fallback_pickup_minutes`,
    `fallback_delivery_minutes_per_km`,
    `model_mode`,
    `active_model_version`,
    `version`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (
        1,
        1,
        1,
        60,
        100,
        15,
        12.00,
        'RULE',
        'eta-rule-v1',
        0,
        0,
        0,
        0
    );


-- =========================================================
-- 2. ETA 预测记录表
-- =========================================================
CREATE TABLE IF NOT EXISTS `eta_prediction` (
                                                `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                `prediction_no` varchar(64) NOT NULL COMMENT 'ETA预测编号，例如 ETA202607030001',
                                                `request_id` varchar(64) DEFAULT NULL COMMENT '请求ID，用于幂等',

                                                `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                `user_id` bigint unsigned DEFAULT NULL COMMENT '用户ID',
                                                `runner_id` bigint unsigned DEFAULT NULL COMMENT '跑腿员ID',
                                                `order_id` bigint unsigned DEFAULT NULL COMMENT '订单ID，下单前估算时为空',
                                                `order_no` varchar(64) DEFAULT NULL COMMENT '订单编号',

                                                `category_id` bigint unsigned NOT NULL COMMENT '订单分类ID',
                                                `pickup_location_id` bigint unsigned NOT NULL COMMENT '取件地点ID',
                                                `delivery_location_id` bigint unsigned NOT NULL COMMENT '送达地点ID',
                                                `pickup_address_detail` varchar(255) DEFAULT NULL COMMENT '取件详细地址',
                                                `delivery_address_detail` varchar(255) DEFAULT NULL COMMENT '送达详细地址',

                                                `item_weight_kg` decimal(10,2) DEFAULT NULL COMMENT '物品重量kg',
                                                `planned_start_time` datetime(3) DEFAULT NULL COMMENT '计划开始时间',

                                                `order_status` tinyint DEFAULT NULL COMMENT '订单状态快照',
                                                `trigger_type` varchar(32) NOT NULL DEFAULT 'PRE_ORDER' COMMENT '触发类型：PRE_ORDER下单前，ORDER_CREATED订单创建，ORDER_ACCEPTED接单，PICKED_UP已取件，LOCATION_UPDATED位置变化，MANUAL手动',

                                                `distance_meters` int NOT NULL DEFAULT '0' COMMENT '预计距离，单位米',
                                                `pickup_minutes` int NOT NULL DEFAULT '0' COMMENT '预计取件分钟数',
                                                `delivery_minutes` int NOT NULL DEFAULT '0' COMMENT '预计配送分钟数',
                                                `total_minutes` int NOT NULL COMMENT '预计总分钟数',

                                                `confidence_low_minutes` int NOT NULL COMMENT '置信区间低值分钟',
                                                `confidence_high_minutes` int NOT NULL COMMENT '置信区间高值分钟',

                                                `predicted_pickup_at` datetime(3) DEFAULT NULL COMMENT '预计取件时间',
                                                `predicted_delivery_at` datetime(3) NOT NULL COMMENT '预计送达时间',
                                                `actual_delivery_at` datetime(3) DEFAULT NULL COMMENT '实际送达时间',
                                                `absolute_error_minutes` decimal(10,2) DEFAULT NULL COMMENT '绝对误差分钟数',

                                                `model_mode` varchar(32) NOT NULL DEFAULT 'RULE' COMMENT '模型模式',
                                                `model_version` varchar(64) NOT NULL DEFAULT 'eta-rule-v1' COMMENT '模型版本',
                                                `factors_json` json DEFAULT NULL COMMENT '影响因子JSON',
                                                `input_snapshot_json` json DEFAULT NULL COMMENT '输入快照JSON',

                                                `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，删除后写入时间戳或主键ID',

                                                PRIMARY KEY (`id`),
                                                UNIQUE KEY `uk_eta_prediction_no_deleted` (`prediction_no`, `deleted`),
                                                UNIQUE KEY `uk_eta_prediction_user_request_deleted` (`user_id`, `request_id`, `deleted`),
                                                KEY `idx_eta_prediction_order_time` (`order_id`, `create_time`),
                                                KEY `idx_eta_prediction_user_time` (`user_id`, `create_time`),
                                                KEY `idx_eta_prediction_model_time` (`model_version`, `create_time`),
                                                KEY `idx_eta_prediction_campus_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ETA预测记录表';


-- =========================================================
-- 3. ETA 回测任务表
-- =========================================================
CREATE TABLE IF NOT EXISTS `eta_backtest_job` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                  `job_no` varchar(64) NOT NULL COMMENT '回测任务编号',
                                                  `request_id` varchar(64) NOT NULL COMMENT '请求ID，用于幂等',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                  `model_version` varchar(64) NOT NULL COMMENT '回测模型版本',
                                                  `start_time` datetime(3) NOT NULL COMMENT '回测开始时间',
                                                  `end_time` datetime(3) NOT NULL COMMENT '回测结束时间',

                                                  `job_status` tinyint NOT NULL DEFAULT '0' COMMENT '任务状态：0待执行，1执行中，2成功，3失败',
                                                  `sample_count` bigint unsigned NOT NULL DEFAULT '0' COMMENT '样本数量',

                                                  `mae_minutes` decimal(10,2) DEFAULT NULL COMMENT '平均绝对误差分钟数',
                                                  `rmse_minutes` decimal(10,2) DEFAULT NULL COMMENT '均方根误差分钟数',
                                                  `within_10_minutes_rate` decimal(10,4) DEFAULT NULL COMMENT '10分钟内准确率',
                                                  `p50_error_minutes` decimal(10,2) DEFAULT NULL COMMENT 'P50误差分钟数',
                                                  `p90_error_minutes` decimal(10,2) DEFAULT NULL COMMENT 'P90误差分钟数',

                                                  `started_at` datetime(3) DEFAULT NULL COMMENT '任务开始执行时间',
                                                  `finished_at` datetime(3) DEFAULT NULL COMMENT '任务结束时间',
                                                  `fail_reason` varchar(512) DEFAULT NULL COMMENT '失败原因',

                                                  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，删除后写入时间戳或主键ID',

                                                  PRIMARY KEY (`id`),
                                                  UNIQUE KEY `uk_eta_backtest_job_no_deleted` (`job_no`, `deleted`),
                                                  UNIQUE KEY `uk_eta_backtest_request_deleted` (`request_id`, `deleted`),
                                                  KEY `idx_eta_backtest_model_time` (`model_version`, `start_time`, `end_time`),
                                                  KEY `idx_eta_backtest_status` (`job_status`),
                                                  KEY `idx_eta_backtest_campus_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ETA回测任务表';


-- =========================================================
-- 4. ETA 模型指标表
-- =========================================================
CREATE TABLE IF NOT EXISTS `eta_model_metric` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                  `model_version` varchar(64) NOT NULL COMMENT '模型版本',
                                                  `sample_count` bigint unsigned NOT NULL DEFAULT '0' COMMENT '样本数量',

                                                  `mae_minutes` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '平均绝对误差分钟数',
                                                  `rmse_minutes` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT '均方根误差分钟数',
                                                  `within_10_minutes_rate` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '10分钟内准确率',
                                                  `p50_error_minutes` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT 'P50误差分钟数',
                                                  `p90_error_minutes` decimal(10,2) NOT NULL DEFAULT '0.00' COMMENT 'P90误差分钟数',

                                                  `period_start` datetime(3) NOT NULL COMMENT '指标统计开始时间',
                                                  `period_end` datetime(3) NOT NULL COMMENT '指标统计结束时间',
                                                  `source_job_id` bigint unsigned DEFAULT NULL COMMENT '来源回测任务ID',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，删除后写入时间戳或主键ID',

                                                  PRIMARY KEY (`id`),
                                                  KEY `idx_eta_metric_model_period` (`model_version`, `period_start`, `period_end`),
                                                  KEY `idx_eta_metric_campus_period` (`school_id`, `campus_id`, `period_start`, `period_end`),
                                                  KEY `idx_eta_metric_job` (`source_job_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='ETA模型指标表';