-- =========================================================
-- V3.0.5__p04_after_sales.sql
-- 阶段：P04 统一售后与进度查询
--
-- 目标：
-- 1. 建立统一售后案件 after_sales_case
-- 2. 建立用户可见/内部可见时间线 after_sales_timeline
-- 3. 建立后台处理备注 after_sales_note
-- 4. 初始化管理端权限
--
-- 设计原则：
-- 1. 原业务表仍保存事实，例如 complaint、refund_record、order_cancel_request、review_appeal。
-- 2. after_sales_case 只负责统一工作流、统一进度、统一后台处理入口。
-- 3. after_sales_timeline 是不可变时间线。
-- 4. after_sales_note 是后台处理备注，默认不展示给用户。
-- 5. 写接口全部 requestId 幂等 + version 乐观锁。
-- =========================================================


-- =========================================================
-- 1. 统一售后案件表
-- =========================================================
CREATE TABLE IF NOT EXISTS `after_sales_case` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                  `case_no` varchar(64) NOT NULL COMMENT '售后案件编号',

                                                  `case_type` tinyint NOT NULL COMMENT '案件类型：1投诉，2订单取消，3退款，4评价申诉，5其他',

                                                  `source_type` varchar(64) NOT NULL COMMENT '来源类型：COMPLAINT、ORDER_CANCEL、REFUND、REVIEW_APPEAL、OTHER',
                                                  `source_id` bigint unsigned NOT NULL COMMENT '来源业务ID',
                                                  `source_no` varchar(64) DEFAULT NULL COMMENT '来源业务编号',

                                                  `order_id` bigint unsigned DEFAULT NULL COMMENT '关联订单ID',
                                                  `order_no` varchar(64) DEFAULT NULL COMMENT '关联订单编号',

                                                  `applicant_id` bigint unsigned NOT NULL COMMENT '申请人/发起人用户ID',
                                                  `applicant_role` tinyint NOT NULL DEFAULT '1' COMMENT '申请人角色：1用户，2跑腿员，3管理员，4系统',

                                                  `respondent_id` bigint unsigned DEFAULT NULL COMMENT '被投诉/被处理对象用户ID',
                                                  `respondent_role` tinyint DEFAULT NULL COMMENT '被处理对象角色：1用户，2跑腿员，3管理员，4系统',

                                                  `title` varchar(128) NOT NULL COMMENT '案件标题',
                                                  `description` varchar(1000) DEFAULT NULL COMMENT '案件描述',

                                                  `case_status` tinyint NOT NULL DEFAULT '0' COMMENT '案件状态：0已提交，1待补充证据，2处理中，3待用户确认，4已解决，5已关闭，6已驳回，7已取消',
                                                  `priority` tinyint NOT NULL DEFAULT '2' COMMENT '优先级：1低，2普通，3高，4紧急',

                                                  `assignee_admin_id` bigint unsigned DEFAULT NULL COMMENT '当前处理管理员ID',

                                                  `sla_deadline` datetime(3) DEFAULT NULL COMMENT 'SLA截止时间',
                                                  `resolved_time` datetime(3) DEFAULT NULL COMMENT '解决时间',
                                                  `closed_time` datetime(3) DEFAULT NULL COMMENT '关闭时间',

                                                  `close_reason` varchar(500) DEFAULT NULL COMMENT '关闭原因',

                                                  `last_event_type` varchar(64) DEFAULT NULL COMMENT '最近事件类型',
                                                  `last_event_time` datetime(3) DEFAULT NULL COMMENT '最近事件时间',

                                                  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                  PRIMARY KEY (`id`),

                                                  UNIQUE KEY `uk_case_no_deleted` (`case_no`, `deleted`),
                                                  UNIQUE KEY `uk_source_deleted` (`source_type`, `source_id`, `deleted`),

                                                  KEY `idx_applicant_time` (`applicant_id`, `create_time`),
                                                  KEY `idx_order_time` (`order_id`, `create_time`),
                                                  KEY `idx_status_priority_time` (`case_status`, `priority`, `create_time`),
                                                  KEY `idx_assignee_status_time` (`assignee_admin_id`, `case_status`, `create_time`),
                                                  KEY `idx_school_campus_status_time` (`school_id`, `campus_id`, `case_status`, `create_time`),
                                                  KEY `idx_source` (`source_type`, `source_id`),
                                                  KEY `idx_last_event_time` (`last_event_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一售后案件表';


-- =========================================================
-- 2. 售后时间线表
-- =========================================================
CREATE TABLE IF NOT EXISTS `after_sales_timeline` (
                                                      `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                      `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                      `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                      `case_id` bigint unsigned NOT NULL COMMENT '售后案件ID',
                                                      `case_no` varchar(64) NOT NULL COMMENT '售后案件编号',

                                                      `event_type` varchar(64) NOT NULL COMMENT '事件类型：CASE_CREATED、EVIDENCE_ADDED、CASE_CANCELLED、ASSIGNED、NOTE_ADDED、CASE_CLOSED等',
                                                      `event_title` varchar(128) NOT NULL COMMENT '事件标题',
                                                      `event_content` varchar(1000) DEFAULT NULL COMMENT '事件内容',

                                                      `from_status` tinyint DEFAULT NULL COMMENT '变更前案件状态',
                                                      `to_status` tinyint DEFAULT NULL COMMENT '变更后案件状态',

                                                      `operator_type` tinyint NOT NULL DEFAULT '4' COMMENT '操作人类型：1用户，2跑腿员，3管理员，4系统',
                                                      `operator_id` bigint unsigned NOT NULL DEFAULT '0' COMMENT '操作人ID',
                                                      `operator_name_snapshot` varchar(128) DEFAULT NULL COMMENT '操作人名称快照',

                                                      `visible_to_user` tinyint NOT NULL DEFAULT '1' COMMENT '是否用户可见：0否，1是',

                                                      `snapshot_json` json DEFAULT NULL COMMENT '事件快照JSON',

                                                      `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                      `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                      `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                      `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                      `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，时间线原则上不删除',

                                                      PRIMARY KEY (`id`),

                                                      KEY `idx_case_time` (`case_id`, `create_time`),
                                                      KEY `idx_case_visible_time` (`case_id`, `visible_to_user`, `create_time`),
                                                      KEY `idx_event_type_time` (`event_type`, `create_time`),
                                                      KEY `idx_school_campus_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一售后时间线表';


-- =========================================================
-- 3. 售后内部备注表
-- =========================================================
CREATE TABLE IF NOT EXISTS `after_sales_note` (
                                                  `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                  `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                  `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                  `case_id` bigint unsigned NOT NULL COMMENT '售后案件ID',
                                                  `case_no` varchar(64) NOT NULL COMMENT '售后案件编号',

                                                  `admin_id` bigint unsigned NOT NULL COMMENT '备注管理员ID',

                                                  `note_type` tinyint NOT NULL DEFAULT '1' COMMENT '备注类型：1普通备注，2处理结论，3风险提示',
                                                  `visibility` tinyint NOT NULL DEFAULT '0' COMMENT '备注可见性：0仅后台，1用户可见',

                                                  `content` varchar(1000) NOT NULL COMMENT '备注内容',

                                                  `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                  `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                  `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                  `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                  `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                  PRIMARY KEY (`id`),

                                                  KEY `idx_case_time` (`case_id`, `create_time`),
                                                  KEY `idx_admin_time` (`admin_id`, `create_time`),
                                                  KEY `idx_visibility_time` (`visibility`, `create_time`),
                                                  KEY `idx_school_campus_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='统一售后内部备注表';


-- =========================================================
-- 4. 初始化 P04 后台权限
--
-- 权限码：
-- after-sales:query   查询售后案件
-- after-sales:assign  分派售后案件
-- after-sales:handle  处理售后案件，备注/关闭
-- =========================================================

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
        'after-sales:manage',
        '统一售后管理',
        1,
        0,
        '/after-sales',
        'after-sales/index',
        'Service',
        930,
        1,
        '统一售后案件、进度、备注、分派与关闭',
        NOW(3),
        NOW(3),
        0,
        0,
        0
    );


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
            'after-sales:query' AS permission_code,
            '查询统一售后案件' AS permission_name,
            3 AS permission_type,
            NULL AS path,
            NULL AS component,
            NULL AS icon,
            931 AS sort_no,
            1 AS permission_status,
            'GET /admin-api/v1/after-sales-cases，GET /admin-api/v1/after-sales-cases/{caseId}' AS remark

        UNION ALL

        SELECT
            'after-sales:assign',
            '分派统一售后案件',
            3,
            NULL,
            NULL,
            NULL,
            932,
            1,
            'POST /admin-api/v1/after-sales-cases/{caseId}/assign'

        UNION ALL

        SELECT
            'after-sales:handle',
            '处理统一售后案件',
            3,
            NULL,
            NULL,
            NULL,
            933,
            1,
            'POST /admin-api/v1/after-sales-cases/{caseId}/notes，POST /admin-api/v1/after-sales-cases/{caseId}/close'
    ) p
        JOIN `admin_permission` parent
             ON parent.permission_code = 'after-sales:manage'
                 AND parent.deleted = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM `admin_permission` existed
    WHERE existed.permission_code = p.permission_code
      AND existed.deleted = 0
);


-- =========================================================
-- 5. 推荐角色授权
--
-- SUPER_ADMIN：全部
-- NORMAL_ADMIN：查询、分派、处理
-- FINANCE_ADMIN：查询
-- =========================================================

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
                                       'after-sales:manage',
                                       'after-sales:query',
                                       'after-sales:assign',
                                       'after-sales:handle'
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
                                       'after-sales:manage',
                                       'after-sales:query',
                                       'after-sales:assign',
                                       'after-sales:handle'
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
                  'after-sales:query'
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