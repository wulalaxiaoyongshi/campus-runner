-- =========================================================
-- P08 智能派单与订单推荐
-- =========================================================

-- 1. 智能派单配置表
CREATE TABLE IF NOT EXISTS `dispatch_config` (
                                                 `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                 `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                 `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                 `enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用智能派单：0否，1是',
                                                 `auto_dispatch_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否允许自动派单：0否，1是',
                                                 `recommend_enabled` tinyint NOT NULL DEFAULT '1' COMMENT '是否启用跑腿员订单推荐：0否，1是',

                                                 `max_candidate_count` int NOT NULL DEFAULT '10' COMMENT '候选跑腿员最大数量',
                                                 `max_dispatch_distance_meters` int NOT NULL DEFAULT '3000' COMMENT '最大派单距离，单位米',
                                                 `dispatch_timeout_seconds` int NOT NULL DEFAULT '60' COMMENT '派单任务超时时间，单位秒',
                                                 `recommend_cache_seconds` int NOT NULL DEFAULT '60' COMMENT '推荐列表缓存秒数',

                                                 `distance_weight` decimal(6,4) NOT NULL DEFAULT '0.4000' COMMENT '距离权重',
                                                 `rating_weight` decimal(6,4) NOT NULL DEFAULT '0.2000' COMMENT '评分权重',
                                                 `credit_weight` decimal(6,4) NOT NULL DEFAULT '0.2000' COMMENT '信用/履约权重',
                                                 `activity_weight` decimal(6,4) NOT NULL DEFAULT '0.2000' COMMENT '活跃度/历史接单权重',

                                                 `model_mode` varchar(32) NOT NULL DEFAULT 'RULE' COMMENT '派单模式：RULE、HYBRID、ML_MODEL',
                                                 `active_model_version` varchar(64) NOT NULL DEFAULT 'dispatch-rule-v1' COMMENT '当前模型版本',

                                                 `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
                                                 `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                 `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                 `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                 `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                 `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                 PRIMARY KEY (`id`),
                                                 UNIQUE KEY `uk_dispatch_config_campus_deleted` (`school_id`, `campus_id`, `deleted`),
                                                 KEY `idx_enabled` (`enabled`),
                                                 KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能派单配置表';


-- 2. 派单任务表
CREATE TABLE IF NOT EXISTS `dispatch_task` (
                                               `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                               `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                               `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                               `task_no` varchar(64) NOT NULL COMMENT '派单任务编号',
                                               `request_id` varchar(64) NOT NULL COMMENT '幂等请求ID',

                                               `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                               `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                               `dispatch_type` varchar(32) NOT NULL COMMENT '派单类型：AUTO、MANUAL、RETRY',
                                               `trigger_source` varchar(32) NOT NULL DEFAULT 'ADMIN' COMMENT '触发来源：ADMIN、SYSTEM、APP',
                                               `task_status` tinyint NOT NULL DEFAULT '0' COMMENT '任务状态：0待执行，1执行中，2成功，3失败，4取消',

                                               `selected_runner_id` bigint unsigned DEFAULT NULL COMMENT '最终选中的跑腿员用户ID',
                                               `selected_runner_name` varchar(64) DEFAULT NULL COMMENT '最终选中跑腿员姓名快照',
                                               `selected_score` decimal(10,4) DEFAULT NULL COMMENT '最终选中跑腿员评分',

                                               `candidate_count` int NOT NULL DEFAULT '0' COMMENT '候选人数',
                                               `fail_reason` varchar(1000) DEFAULT NULL COMMENT '失败原因',

                                               `started_at` datetime(3) DEFAULT NULL COMMENT '开始时间',
                                               `finished_at` datetime(3) DEFAULT NULL COMMENT '完成时间',

                                               `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
                                               `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                               `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                               `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                               `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                               `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                               PRIMARY KEY (`id`),
                                               UNIQUE KEY `uk_dispatch_task_no_deleted` (`task_no`, `deleted`),
                                               UNIQUE KEY `uk_dispatch_request_deleted` (`request_id`, `deleted`),
                                               KEY `idx_order_id` (`order_id`),
                                               KEY `idx_order_no` (`order_no`),
                                               KEY `idx_task_status_time` (`task_status`, `create_time`),
                                               KEY `idx_selected_runner` (`selected_runner_id`),
                                               KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='智能派单任务表';


-- 3. 派单任务候选跑腿员表
CREATE TABLE IF NOT EXISTS `dispatch_task_candidate` (
                                                         `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                         `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                         `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                         `task_id` bigint unsigned DEFAULT NULL COMMENT '派单任务ID，可为空，单独计算候选人时为空',
                                                         `task_no` varchar(64) DEFAULT NULL COMMENT '派单任务编号',

                                                         `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                                         `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                                         `runner_id` bigint unsigned NOT NULL COMMENT '跑腿员用户ID',
                                                         `runner_name` varchar(64) DEFAULT NULL COMMENT '跑腿员姓名快照',
                                                         `runner_phone` varchar(20) DEFAULT NULL COMMENT '跑腿员手机号快照',

                                                         `distance_meters` decimal(12,2) DEFAULT NULL COMMENT '跑腿员到取件点距离，单位米',
                                                         `distance_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '距离得分',
                                                         `rating_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '评分得分',
                                                         `credit_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '信用/履约得分',
                                                         `activity_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '活跃度得分',
                                                         `total_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '综合得分',

                                                         `score_detail_json` json DEFAULT NULL COMMENT '评分明细JSON',
                                                         `candidate_status` tinyint NOT NULL DEFAULT '0' COMMENT '候选状态：0候选，1已选中，2已跳过',

                                                         `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
                                                         `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                         `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                         `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                         `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                         `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                         PRIMARY KEY (`id`),
                                                         KEY `idx_task_score` (`task_id`, `total_score`),
                                                         KEY `idx_order_score` (`order_id`, `total_score`),
                                                         KEY `idx_runner_id` (`runner_id`),
                                                         KEY `idx_candidate_status` (`candidate_status`),
                                                         KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='派单候选跑腿员表';


-- 4. 跑腿员订单推荐表
CREATE TABLE IF NOT EXISTS `runner_order_recommendation` (
                                                             `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                             `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                             `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                             `recommendation_no` varchar(64) NOT NULL COMMENT '推荐编号',
                                                             `runner_id` bigint unsigned NOT NULL COMMENT '跑腿员用户ID',
                                                             `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                                             `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                                             `recommend_score` decimal(10,4) NOT NULL DEFAULT '0.0000' COMMENT '推荐得分',
                                                             `distance_meters` decimal(12,2) DEFAULT NULL COMMENT '跑腿员到取件点距离',
                                                             `reason_text` varchar(255) DEFAULT NULL COMMENT '推荐理由',
                                                             `model_version` varchar(64) NOT NULL DEFAULT 'dispatch-rule-v1' COMMENT '推荐模型版本',

                                                             `recommend_status` tinyint NOT NULL DEFAULT '0' COMMENT '推荐状态：0有效，1已点击，2已忽略，3已接单，4已过期',
                                                             `expire_time` datetime(3) DEFAULT NULL COMMENT '推荐过期时间',

                                                             `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
                                                             `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                             `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                             `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                             `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                             `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                             PRIMARY KEY (`id`),
                                                             UNIQUE KEY `uk_recommendation_no_deleted` (`recommendation_no`, `deleted`),
                                                             UNIQUE KEY `uk_runner_order_deleted` (`runner_id`, `order_id`, `deleted`),
                                                             KEY `idx_runner_status_time` (`runner_id`, `recommend_status`, `create_time`),
                                                             KEY `idx_order_id` (`order_id`),
                                                             KEY `idx_expire_time` (`expire_time`),
                                                             KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='跑腿员订单推荐表';


-- 5. 跑腿员推荐反馈表
CREATE TABLE IF NOT EXISTS `runner_recommendation_feedback` (
                                                                `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                                `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                                `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                                `feedback_no` varchar(64) NOT NULL COMMENT '反馈编号',
                                                                `request_id` varchar(64) NOT NULL COMMENT '幂等请求ID',

                                                                `recommendation_id` bigint unsigned NOT NULL COMMENT '推荐记录ID',
                                                                `recommendation_no` varchar(64) NOT NULL COMMENT '推荐编号',
                                                                `runner_id` bigint unsigned NOT NULL COMMENT '跑腿员用户ID',
                                                                `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                                                `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                                                `feedback_type` varchar(32) NOT NULL COMMENT '反馈类型：VIEW、CLICK、IGNORE、ACCEPT、DISLIKE',
                                                                `feedback_remark` varchar(255) DEFAULT NULL COMMENT '反馈备注',

                                                                `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                                `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                                `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                                `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                                `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                                PRIMARY KEY (`id`),
                                                                UNIQUE KEY `uk_feedback_no_deleted` (`feedback_no`, `deleted`),
                                                                UNIQUE KEY `uk_runner_request_deleted` (`runner_id`, `request_id`, `deleted`),
                                                                KEY `idx_recommendation_id` (`recommendation_id`),
                                                                KEY `idx_runner_time` (`runner_id`, `create_time`),
                                                                KEY `idx_order_id` (`order_id`),
                                                                KEY `idx_feedback_type` (`feedback_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='跑腿员推荐反馈表';


-- 6. 初始化默认派单配置
INSERT INTO dispatch_config (
    school_id,
    campus_id,
    enabled,
    auto_dispatch_enabled,
    recommend_enabled,
    max_candidate_count,
    max_dispatch_distance_meters,
    dispatch_timeout_seconds,
    recommend_cache_seconds,
    distance_weight,
    rating_weight,
    credit_weight,
    activity_weight,
    model_mode,
    active_model_version,
    version,
    create_user,
    update_user,
    deleted
)
SELECT
    1,
    1,
    1,
    1,
    1,
    10,
    3000,
    60,
    60,
    0.4000,
    0.2000,
    0.2000,
    0.2000,
    'RULE',
    'dispatch-rule-v1',
    0,
    0,
    0,
    0
WHERE NOT EXISTS (
    SELECT 1
    FROM dispatch_config
    WHERE school_id = 1
      AND campus_id = 1
      AND deleted = 0
);