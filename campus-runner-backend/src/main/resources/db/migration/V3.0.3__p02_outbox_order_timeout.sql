-- =========================================================
-- V3.0.3__p02_outbox_order_timeout.sql
-- 阶段：P02 Outbox、RocketMQ 延时消息与订单超时自动处理
--
-- 本脚本包含：
-- 1. outbox_event：本地消息表，保障业务事务与消息发布最终一致。
-- 2. mq_consume_record：MQ 消费幂等记录。
-- 3. order_timeout_rule：订单超时规则表。
-- 4. order_timeout_task：订单超时任务表。
-- 5. admin_permission：后台订单超时权限。
-- 6. admin_role_permission：角色授权。
--
-- 企业级设计原则：
-- 1. RocketMQ 只负责到点触发，不作为业务最终状态依据。
-- 2. 是否关闭订单必须二次检查 campus_order 当前状态。
-- 3. 超时任务使用 task_status + version 乐观锁抢占。
-- 4. Outbox 使用 event_key 唯一键防重复事件。
-- 5. 消费记录使用 consume_key 唯一键防重复消费。
-- =========================================================


-- =========================================================
-- 1. Outbox 本地消息表
-- =========================================================
CREATE TABLE IF NOT EXISTS `outbox_event` (
                                              `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                              `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                              `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                              `event_no` varchar(64) NOT NULL COMMENT '事件编号',
                                              `event_key` varchar(128) NOT NULL COMMENT '事件幂等键，例如 ORDER_TIMEOUT_TASK:1',

                                              `event_type` varchar(64) NOT NULL COMMENT '事件类型，例如 ORDER_TIMEOUT_CREATED',
                                              `aggregate_type` varchar(64) NOT NULL COMMENT '聚合类型，例如 ORDER、ORDER_TIMEOUT_TASK',
                                              `aggregate_id` bigint unsigned NOT NULL COMMENT '聚合ID',
                                              `aggregate_no` varchar(64) DEFAULT NULL COMMENT '聚合业务编号',

                                              `mq_topic` varchar(128) NOT NULL COMMENT 'RocketMQ Topic',
                                              `mq_tag` varchar(128) DEFAULT NULL COMMENT 'RocketMQ Tag',
                                              `mq_keys` varchar(255) DEFAULT NULL COMMENT 'RocketMQ Keys',

                                              `event_payload` json NOT NULL COMMENT '事件载荷JSON',

                                              `event_status` tinyint NOT NULL DEFAULT '0' COMMENT '事件状态：0待发布，1已发布，2发布失败，3死信，4已取消',
                                              `scheduled_time` datetime(3) DEFAULT NULL COMMENT '期望投递时间，RocketMQ 5.x 定时消息使用',
                                              `published_time` datetime(3) DEFAULT NULL COMMENT '发布时间',

                                              `retry_count` int NOT NULL DEFAULT '0' COMMENT '发布重试次数',
                                              `max_retry_count` int NOT NULL DEFAULT '5' COMMENT '最大发布重试次数',
                                              `next_retry_time` datetime(3) DEFAULT NULL COMMENT '下一次发布重试时间',

                                              `rocketmq_message_id` varchar(128) DEFAULT NULL COMMENT 'RocketMQ 返回的消息ID',
                                              `fail_reason` varchar(1000) DEFAULT NULL COMMENT '失败原因',

                                              `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                              `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                              `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                              `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                              `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                              `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                              PRIMARY KEY (`id`),
                                              UNIQUE KEY `uk_event_no_deleted` (`event_no`, `deleted`),
                                              UNIQUE KEY `uk_event_key_deleted` (`event_key`, `deleted`),

                                              KEY `idx_status_next_retry` (`event_status`, `next_retry_time`),
                                              KEY `idx_topic_tag_status` (`mq_topic`, `mq_tag`, `event_status`),
                                              KEY `idx_aggregate` (`aggregate_type`, `aggregate_id`),
                                              KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Outbox本地消息表';


-- =========================================================
-- 2. MQ 消费幂等记录表
-- =========================================================
CREATE TABLE IF NOT EXISTS `mq_consume_record` (
                                                   `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                   `consumer_group` varchar(128) NOT NULL COMMENT '消费者组',
                                                   `topic` varchar(128) NOT NULL COMMENT '消息Topic',
                                                   `tag` varchar(128) DEFAULT NULL COMMENT '消息Tag',
                                                   `message_id` varchar(128) DEFAULT NULL COMMENT 'RocketMQ消息ID',
                                                   `message_keys` varchar(255) DEFAULT NULL COMMENT '消息Keys',

                                                   `consume_key` varchar(255) NOT NULL COMMENT '消费幂等键，建议 consumerGroup:topic:keys',
                                                   `biz_type` varchar(64) DEFAULT NULL COMMENT '业务类型',
                                                   `biz_id` bigint unsigned DEFAULT NULL COMMENT '业务ID',
                                                   `biz_no` varchar(64) DEFAULT NULL COMMENT '业务编号',

                                                   `consume_status` tinyint NOT NULL DEFAULT '0' COMMENT '消费状态：0处理中，1成功，2失败',
                                                   `consume_count` int NOT NULL DEFAULT '1' COMMENT '消费次数',

                                                   `first_consume_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '首次消费时间',
                                                   `last_consume_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近消费时间',
                                                   `success_time` datetime(3) DEFAULT NULL COMMENT '消费成功时间',
                                                   `fail_reason` varchar(1000) DEFAULT NULL COMMENT '失败原因',

                                                   `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                   `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                   `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                   `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                   `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                   PRIMARY KEY (`id`),
                                                   UNIQUE KEY `uk_consume_key_deleted` (`consume_key`, `deleted`),

                                                   KEY `idx_topic_group_time` (`topic`, `consumer_group`, `last_consume_time`),
                                                   KEY `idx_biz` (`biz_type`, `biz_id`),
                                                   KEY `idx_status_time` (`consume_status`, `last_consume_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='MQ消费幂等记录表';


-- =========================================================
-- 3. 订单超时规则表
-- =========================================================
CREATE TABLE IF NOT EXISTS `order_timeout_rule` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                    `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID，0表示全局规则',
                                                    `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID，0表示全局规则',

                                                    `rule_code` varchar(64) NOT NULL COMMENT '规则编码，例如 WAIT_PAY_AUTO_CLOSE',
                                                    `rule_name` varchar(128) NOT NULL COMMENT '规则名称',

                                                    `trigger_order_status` tinyint NOT NULL COMMENT '触发订单状态，例如0待支付',
                                                    `trigger_pay_status` tinyint DEFAULT NULL COMMENT '触发支付状态，例如0未支付',
                                                    `trigger_fund_status` tinyint DEFAULT NULL COMMENT '触发资金状态，例如0未冻结',

                                                    `timeout_minutes` int NOT NULL COMMENT '超时时间，单位分钟',
                                                    `timeout_action` tinyint NOT NULL DEFAULT '1' COMMENT '超时动作：1自动关闭订单，2仅告警，3仅记录任务',
                                                    `rule_status` tinyint NOT NULL DEFAULT '1' COMMENT '规则状态：0禁用，1启用',

                                                    `mq_topic` varchar(128) NOT NULL COMMENT 'RocketMQ Topic',
                                                    `mq_tag` varchar(128) NOT NULL COMMENT 'RocketMQ Tag',

                                                    `max_retry_count` int NOT NULL DEFAULT '5' COMMENT '任务最大重试次数',
                                                    `remark` varchar(255) DEFAULT NULL COMMENT '备注',

                                                    `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_rule_code_deleted` (`rule_code`, `deleted`),

                                                    KEY `idx_school_campus_status` (`school_id`, `campus_id`, `rule_status`),
                                                    KEY `idx_trigger_status` (`trigger_order_status`, `trigger_pay_status`, `trigger_fund_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单超时规则表';


-- =========================================================
-- 4. 订单超时任务表
-- =========================================================
CREATE TABLE IF NOT EXISTS `order_timeout_task` (
                                                    `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                    `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                    `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                    `task_no` varchar(64) NOT NULL COMMENT '超时任务编号',
                                                    `rule_code` varchar(64) NOT NULL COMMENT '规则编码',

                                                    `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                                    `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                                    `user_id` bigint unsigned NOT NULL COMMENT '下单用户ID',
                                                    `runner_id` bigint unsigned DEFAULT NULL COMMENT '跑腿员ID，待支付订单通常为空',

                                                    `origin_order_status` tinyint NOT NULL COMMENT '创建任务时订单状态',
                                                    `origin_pay_status` tinyint NOT NULL COMMENT '创建任务时支付状态',
                                                    `origin_fund_status` tinyint NOT NULL COMMENT '创建任务时资金状态',

                                                    `timeout_minutes` int NOT NULL COMMENT '超时时间，单位分钟',
                                                    `timeout_time` datetime(3) NOT NULL COMMENT '超时触发时间',
                                                    `timeout_action` tinyint NOT NULL DEFAULT '1' COMMENT '超时动作：1自动关闭订单，2仅告警，3仅记录任务',

                                                    `task_status` tinyint NOT NULL DEFAULT '0' COMMENT '任务状态：0待处理，1处理中，2成功，3失败，4死信，5已取消，6已跳过',
                                                    `process_time` datetime(3) DEFAULT NULL COMMENT '处理时间',
                                                    `process_result` varchar(500) DEFAULT NULL COMMENT '处理结果说明',
                                                    `fail_reason` varchar(1000) DEFAULT NULL COMMENT '失败原因',

                                                    `retry_count` int NOT NULL DEFAULT '0' COMMENT '任务处理重试次数',
                                                    `max_retry_count` int NOT NULL DEFAULT '5' COMMENT '最大重试次数',
                                                    `next_retry_time` datetime(3) DEFAULT NULL COMMENT '下一次重试时间',

                                                    `outbox_event_id` bigint unsigned DEFAULT NULL COMMENT '关联Outbox事件ID',
                                                    `rocketmq_message_id` varchar(128) DEFAULT NULL COMMENT 'RocketMQ消息ID',
                                                    `rocketmq_topic` varchar(128) DEFAULT NULL COMMENT 'RocketMQ Topic',
                                                    `rocketmq_tag` varchar(128) DEFAULT NULL COMMENT 'RocketMQ Tag',

                                                    `cancel_user` bigint unsigned DEFAULT NULL COMMENT '取消人管理员ID',
                                                    `cancel_time` datetime(3) DEFAULT NULL COMMENT '取消时间',
                                                    `cancel_reason` varchar(500) DEFAULT NULL COMMENT '取消原因',

                                                    `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                    `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                    `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                    `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                    PRIMARY KEY (`id`),
                                                    UNIQUE KEY `uk_task_no_deleted` (`task_no`, `deleted`),
                                                    UNIQUE KEY `uk_order_rule_deleted` (`order_id`, `rule_code`, `deleted`),

                                                    KEY `idx_school_campus_status_time` (`school_id`, `campus_id`, `task_status`, `timeout_time`),
                                                    KEY `idx_order_id` (`order_id`),
                                                    KEY `idx_order_no` (`order_no`),
                                                    KEY `idx_rule_status` (`rule_code`, `task_status`),
                                                    KEY `idx_timeout_time` (`timeout_time`),
                                                    KEY `idx_next_retry_time` (`next_retry_time`),
                                                    KEY `idx_outbox_event_id` (`outbox_event_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单超时任务表';


-- =========================================================
-- 5. 初始化订单超时规则
--
-- 当前第一版规则：
-- 待支付订单 15 分钟未支付，自动关闭。
-- =========================================================
INSERT IGNORE INTO `order_timeout_rule`
(
    `school_id`,
    `campus_id`,
    `rule_code`,
    `rule_name`,
    `trigger_order_status`,
    `trigger_pay_status`,
    `trigger_fund_status`,
    `timeout_minutes`,
    `timeout_action`,
    `rule_status`,
    `mq_topic`,
    `mq_tag`,
    `max_retry_count`,
    `remark`,
    `version`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (
        1,
        1,
        'WAIT_PAY_AUTO_CLOSE',
        '待支付订单超时自动关闭',
        0,
        0,
        0,
        15,
        1,
        1,
        'campus_runner_order_timeout',
        'ORDER_WAIT_PAY_TIMEOUT',
        5,
        '用户创建订单后15分钟仍未支付，系统自动关闭订单',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    );


-- =========================================================
-- 6. 后台订单超时权限
-- =========================================================

-- 6.1 顶级菜单：订单超时
INSERT IGNORE INTO `admin_permission`
(
    `permission_code`,
    `permission_name`,
    `permission_type`,
    `parent_id`,
    `path`,
    `component`,
    `icon`,
    `sort_no`,
    `permission_status`,
    `remark`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    (
        'order-timeout:manage',
        '订单超时管理',
        1,
        0,
        '/order-timeout',
        'order-timeout/index',
        'Clock',
        910,
        1,
        '订单超时规则和超时任务管理',
        NOW(3),
        NOW(3),
        0,
        0,
        0
    );

-- 6.2 接口权限
INSERT IGNORE INTO `admin_permission`
(
    `permission_code`,
    `permission_name`,
    `permission_type`,
    `parent_id`,
    `path`,
    `component`,
    `icon`,
    `sort_no`,
    `permission_status`,
    `remark`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    p.permission_code,
    p.permission_name,
    p.permission_type,
    parent.id,
    p.path,
    p.component,
    p.icon,
    p.sort_no,
    p.permission_status,
    p.remark,
    NOW(3),
    NOW(3),
    0,
    0,
    0
FROM
    (
        SELECT
            'order-timeout:rule:query' AS permission_code,
            '订单超时规则查询' AS permission_name,
            3 AS permission_type,
            NULL AS path,
            NULL AS component,
            NULL AS icon,
            911 AS sort_no,
            1 AS permission_status,
            'GET /admin-api/v1/order-timeout-rules' AS remark

        UNION ALL

        SELECT
            'order-timeout:rule:update',
            '订单超时规则修改',
            3,
            NULL,
            NULL,
            NULL,
            912,
            1,
            'PUT /admin-api/v1/order-timeout-rules/{ruleCode}'

        UNION ALL

        SELECT
            'order-timeout:task:query',
            '订单超时任务查询',
            3,
            NULL,
            NULL,
            NULL,
            913,
            1,
            'GET /admin-api/v1/order-timeout-tasks，GET /admin-api/v1/order-timeout-tasks/{taskId}'

        UNION ALL

        SELECT
            'order-timeout:task:scan',
            '订单超时任务补偿扫描',
            3,
            NULL,
            NULL,
            NULL,
            914,
            1,
            'POST /admin-api/v1/order-timeout-tasks/compensation-scan'

        UNION ALL

        SELECT
            'order-timeout:task:retry',
            '订单超时任务重试',
            3,
            NULL,
            NULL,
            NULL,
            915,
            1,
            'POST /admin-api/v1/order-timeout-tasks/{taskId}/retry'

        UNION ALL

        SELECT
            'order-timeout:task:cancel',
            '订单超时任务取消',
            3,
            NULL,
            NULL,
            NULL,
            916,
            1,
            'POST /admin-api/v1/order-timeout-tasks/{taskId}/cancel'
    ) p
        JOIN `admin_permission` parent
             ON parent.permission_code = 'order-timeout:manage'
                 AND parent.deleted = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM `admin_permission` existed
    WHERE existed.permission_code = p.permission_code
      AND existed.deleted = 0
);


-- =========================================================
-- 7. 角色授权
--
-- 推荐：
-- SUPER_ADMIN：全部权限
-- NORMAL_ADMIN：规则查询、任务查询、补偿扫描、重试、取消
-- FINANCE_ADMIN：只查询
-- =========================================================

-- 7.1 超级管理员：全部权限
INSERT IGNORE INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    r.id,
    p.id,
    NOW(3),
    NOW(3),
    0,
    0,
    0
FROM `admin_role` r
         JOIN `admin_permission` p
              ON p.permission_code IN (
                                       'order-timeout:manage',
                                       'order-timeout:rule:query',
                                       'order-timeout:rule:update',
                                       'order-timeout:task:query',
                                       'order-timeout:task:scan',
                                       'order-timeout:task:retry',
                                       'order-timeout:task:cancel'
                  )
                  AND p.deleted = 0
WHERE r.role_code = 'SUPER_ADMIN'
  AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1
    FROM `admin_role_permission` rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
      AND rp.deleted = 0
);

-- 7.2 普通管理员：可处理订单超时任务
INSERT IGNORE INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    r.id,
    p.id,
    NOW(3),
    NOW(3),
    0,
    0,
    0
FROM `admin_role` r
         JOIN `admin_permission` p
              ON p.permission_code IN (
                                       'order-timeout:rule:query',
                                       'order-timeout:task:query',
                                       'order-timeout:task:scan',
                                       'order-timeout:task:retry',
                                       'order-timeout:task:cancel'
                  )
                  AND p.deleted = 0
WHERE r.role_code = 'NORMAL_ADMIN'
  AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1
    FROM `admin_role_permission` rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
      AND rp.deleted = 0
);

-- 7.3 财务管理员：只允许查看
INSERT IGNORE INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_time`,
    `update_time`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    r.id,
    p.id,
    NOW(3),
    NOW(3),
    0,
    0,
    0
FROM `admin_role` r
         JOIN `admin_permission` p
              ON p.permission_code IN (
                                       'order-timeout:rule:query',
                                       'order-timeout:task:query'
                  )
                  AND p.deleted = 0
WHERE r.role_code = 'FINANCE_ADMIN'
  AND r.deleted = 0
  AND NOT EXISTS (
    SELECT 1
    FROM `admin_role_permission` rp
    WHERE rp.role_id = r.id
      AND rp.permission_id = p.id
      AND rp.deleted = 0
);