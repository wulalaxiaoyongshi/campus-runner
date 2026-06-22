-- =========================================================
-- V3.0.1__monitor_alert.sql
-- 模块：P01 工程基线、监控与告警
--
-- 本脚本包含：
-- 1. business_alert：业务告警主表
-- 2. alert_handle_record：告警处理记录表
-- 3. admin_permission：监控告警权限
-- 4. admin_role_permission：给角色授权
--
-- 设计原则：
-- 1. 告警表必须带 school_id、campus_id，用于普通管理员数据范围隔离。
-- 2. 告警确认、解决使用 version 乐观锁，防止多人并发处理覆盖。
-- 3. 告警处理记录只追加，不修改，不物理删除。
-- 4. 权限 SQL 使用 INSERT IGNORE，重复执行不报错。
-- =========================================================

-- =========================================================
-- 1. 业务告警主表
-- =========================================================
CREATE TABLE IF NOT EXISTS `business_alert` (
                                                `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                `alert_no` varchar(64) NOT NULL COMMENT '告警编号',
    `alert_title` varchar(128) NOT NULL COMMENT '告警标题',
    `alert_content` varchar(1000) NOT NULL COMMENT '告警内容',

    `alert_type` tinyint NOT NULL COMMENT '告警类型：1订单超时，2支付异常，3退款异常，4提现异常，5投诉积压，6幂等异常，7系统异常，8AI异常，9风控异常',
    `alert_level` tinyint NOT NULL COMMENT '告警级别：1提示，2一般，3严重，4紧急',
    `alert_status` tinyint NOT NULL DEFAULT '0' COMMENT '告警状态：0未确认，1已确认，2已解决，3已忽略',

    `biz_type` varchar(64) DEFAULT NULL COMMENT '关联业务类型，例如 ORDER、WITHDRAW、COMPLAINT、IDEMPOTENT、AI',
    `biz_id` bigint unsigned DEFAULT NULL COMMENT '关联业务ID',
    `biz_no` varchar(64) DEFAULT NULL COMMENT '关联业务编号',

    `source_system` varchar(64) NOT NULL DEFAULT 'campus-runner-backend' COMMENT '告警来源系统',
    `source_module` varchar(64) DEFAULT NULL COMMENT '告警来源模块，例如 order、withdraw、ai',
    `trigger_rule` varchar(255) DEFAULT NULL COMMENT '触发规则说明',

    `first_trigger_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '首次触发时间',
    `last_trigger_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '最近触发时间',
    `trigger_count` int NOT NULL DEFAULT '1' COMMENT '触发次数',

    `acknowledge_user` bigint unsigned DEFAULT NULL COMMENT '确认人管理员ID',
    `acknowledge_time` datetime(3) DEFAULT NULL COMMENT '确认时间',

    `resolve_user` bigint unsigned DEFAULT NULL COMMENT '解决人管理员ID',
    `resolve_time` datetime(3) DEFAULT NULL COMMENT '解决时间',
    `resolve_remark` varchar(500) DEFAULT NULL COMMENT '解决说明',

    `extra_json` json DEFAULT NULL COMMENT '扩展信息JSON，例如阈值、当前值、错误堆栈摘要',

    `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
    `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
    `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，告警原则上不建议删除',

    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_alert_no_deleted` (`alert_no`, `deleted`),

    KEY `idx_school_campus_status_level_time` (`school_id`, `campus_id`, `alert_status`, `alert_level`, `create_time`),
    KEY `idx_school_campus_type_time` (`school_id`, `campus_id`, `alert_type`, `create_time`),
    KEY `idx_alert_status_time` (`alert_status`, `create_time`),
    KEY `idx_alert_level_time` (`alert_level`, `create_time`),
    KEY `idx_biz_type_id` (`biz_type`, `biz_id`),
    KEY `idx_biz_no` (`biz_no`),
    KEY `idx_last_trigger_time` (`last_trigger_time`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务告警主表';


-- =========================================================
-- 2. 告警处理记录表
-- =========================================================
CREATE TABLE IF NOT EXISTS `alert_handle_record` (
                                                     `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                     `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                     `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                     `alert_id` bigint unsigned NOT NULL COMMENT '告警ID',
                                                     `alert_no` varchar(64) NOT NULL COMMENT '告警编号快照',

    `handle_type` tinyint NOT NULL COMMENT '处理类型：1确认，2解决，3忽略，4重新打开',
    `before_status` tinyint NOT NULL COMMENT '处理前状态',
    `after_status` tinyint NOT NULL COMMENT '处理后状态',

    `handle_user` bigint unsigned NOT NULL COMMENT '处理人管理员ID',
    `handle_username` varchar(64) NOT NULL COMMENT '处理人用户名快照',
    `handle_remark` varchar(500) DEFAULT NULL COMMENT '处理说明',

    `request_id` varchar(64) DEFAULT NULL COMMENT '本次处理幂等请求ID',
    `request_ip` varchar(64) DEFAULT NULL COMMENT '请求IP',
    `trace_id` varchar(128) DEFAULT NULL COMMENT '链路追踪ID',

    `handle_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '处理时间',

    `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
    `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
    `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
    `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
    `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，处理记录原则上不建议删除',

    PRIMARY KEY (`id`),

    KEY `idx_alert_id_time` (`alert_id`, `handle_time`),
    KEY `idx_alert_no_time` (`alert_no`, `handle_time`),
    KEY `idx_school_campus_time` (`school_id`, `campus_id`, `handle_time`),
    KEY `idx_handle_user_time` (`handle_user`, `handle_time`),
    KEY `idx_request_id` (`request_id`)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务告警处理记录表';


-- =========================================================
-- 3. 监控与告警权限
-- =========================================================

-- 3.1 顶级菜单：监控告警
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
  'monitor:manage',
  '监控告警',
  1,
  0,
  '/monitor',
  'monitor/index',
  'Monitor',
  900,
  1,
  '监控告警顶级菜单',
  NOW(3),
  NOW(3),
  0,
  0,
  0
);

-- 3.2 接口权限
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
            'monitor:overview:query' AS permission_code,
            '监控概览查看' AS permission_name,
            3 AS permission_type,
            NULL AS path,
            NULL AS component,
            NULL AS icon,
            901 AS sort_no,
            1 AS permission_status,
            'GET /admin-api/v1/monitor/overview' AS remark

        UNION ALL

        SELECT
            'monitor:alert:query',
            '业务告警查询',
            3,
            NULL,
            NULL,
            NULL,
            902,
            1,
            'GET /admin-api/v1/monitor/alerts，GET /admin-api/v1/monitor/alerts/{alertId}'

        UNION ALL

        SELECT
            'monitor:alert:acknowledge',
            '业务告警确认',
            3,
            NULL,
            NULL,
            NULL,
            903,
            1,
            'POST /admin-api/v1/monitor/alerts/{alertId}/acknowledge'

        UNION ALL

        SELECT
            'monitor:alert:resolve',
            '业务告警解决',
            3,
            NULL,
            NULL,
            NULL,
            904,
            1,
            'POST /admin-api/v1/monitor/alerts/{alertId}/resolve'
    ) p
        JOIN `admin_permission` parent
             ON parent.permission_code = 'monitor:manage'
                 AND parent.deleted = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM `admin_permission` existed
    WHERE existed.permission_code = p.permission_code
      AND existed.deleted = 0
);


-- =========================================================
-- 4. 给角色授权
--
-- 推荐授权：
-- 1. SUPER_ADMIN：全部监控权限
-- 2. NORMAL_ADMIN：查询、确认、解决
-- 3. FINANCE_ADMIN：查询、确认，是否允许解决可按你实际业务决定
--
-- 这里采用基于 role_code 和 permission_code 的授权方式，
-- 不硬编码 role_id、permission_id。
-- =========================================================

-- 4.1 超级管理员：全部权限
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
                                       'monitor:manage',
                                       'monitor:overview:query',
                                       'monitor:alert:query',
                                       'monitor:alert:acknowledge',
                                       'monitor:alert:resolve'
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

-- 4.2 普通管理员：概览、查询、确认、解决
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
                                       'monitor:overview:query',
                                       'monitor:alert:query',
                                       'monitor:alert:acknowledge',
                                       'monitor:alert:resolve'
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

-- 4.3 财务管理员：概览、查询、确认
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
                                       'monitor:overview:query',
                                       'monitor:alert:query',
                                       'monitor:alert:acknowledge'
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