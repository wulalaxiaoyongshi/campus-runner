-- =========================================================
-- V3.0.4__p03_review_credit.sql
-- 阶段：P03 评价与信用体系
--
-- 包含：
-- 1. credit_rule：信用规则表
-- 2. credit_account：信用账户汇总表
-- 3. credit_record：信用流水表
-- 4. order_review：订单评价表
-- 5. review_evidence：评价证据表
-- 6. review_appeal：评价申诉表
-- 7. P03 管理端权限
-- 8. 推荐角色授权
--
-- 设计原则：
-- 1. 评价事实不可覆盖。
-- 2. 信用账户只能由信用流水驱动。
-- 3. 申诉处理不物理删除评价，只调整可见性和信用影响。
-- 4. 写接口通过 requestId/idempotent_record + 唯一索引防重复。
-- 5. 聚合根全部保留 version 乐观锁。
-- =========================================================


-- =========================================================
-- 1. 信用规则表
-- =========================================================
CREATE TABLE IF NOT EXISTS `credit_rule` (
                                             `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                             `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                             `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                             `rule_code` varchar(64) NOT NULL COMMENT '规则编码，例如 REVIEW_POSITIVE',
                                             `rule_name` varchar(128) NOT NULL COMMENT '规则名称',

                                             `scene` varchar(64) NOT NULL COMMENT '场景：ORDER_REVIEW、REVIEW_APPEAL、ADMIN_ADJUST',
                                             `subject_role` tinyint NOT NULL DEFAULT '0' COMMENT '作用对象角色：0不限，1用户，2跑腿员',

                                             `min_rating` tinyint DEFAULT NULL COMMENT '最低评分，评价场景使用',
                                             `max_rating` tinyint DEFAULT NULL COMMENT '最高评分，评价场景使用',

                                             `change_score` int NOT NULL DEFAULT '0' COMMENT '信用分变化值，可正可负',
                                             `daily_limit` int DEFAULT NULL COMMENT '单日触发次数限制，NULL表示不限制',

                                             `rule_status` tinyint NOT NULL DEFAULT '1' COMMENT '规则状态：0禁用，1启用',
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
                                             KEY `idx_scene_status` (`scene`, `rule_status`),
                                             KEY `idx_rating_range` (`scene`, `min_rating`, `max_rating`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='信用规则表';


-- =========================================================
-- 2. 信用账户汇总表
-- =========================================================
CREATE TABLE IF NOT EXISTS `credit_account` (
                                                `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                `user_id` bigint unsigned NOT NULL COMMENT '用户ID，对应 sys_user.id',

                                                `credit_score` int NOT NULL DEFAULT '100' COMMENT '信用分，默认100',
                                                `level_code` varchar(32) NOT NULL DEFAULT 'A' COMMENT '信用等级：S/A/B/C/D',

                                                `total_review_count` int NOT NULL DEFAULT '0' COMMENT '收到评价总数',
                                                `positive_count` int NOT NULL DEFAULT '0' COMMENT '正向评价/加分次数',
                                                `negative_count` int NOT NULL DEFAULT '0' COMMENT '负向评价/扣分次数',
                                                `appeal_count` int NOT NULL DEFAULT '0' COMMENT '申诉次数',
                                                `appeal_success_count` int NOT NULL DEFAULT '0' COMMENT '申诉成功次数',
                                                `manual_adjust_count` int NOT NULL DEFAULT '0' COMMENT '人工调整次数',

                                                `account_status` tinyint NOT NULL DEFAULT '1' COMMENT '账户状态：0冻结，1正常',

                                                `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                                `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                PRIMARY KEY (`id`),
                                                UNIQUE KEY `uk_user_deleted` (`user_id`, `deleted`),
                                                KEY `idx_school_campus_level` (`school_id`, `campus_id`, `level_code`),
                                                KEY `idx_credit_score` (`credit_score`),
                                                KEY `idx_update_time` (`update_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='信用账户汇总表';


-- =========================================================
-- 3. 信用流水表
-- =========================================================
CREATE TABLE IF NOT EXISTS `credit_record` (
                                               `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                               `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                               `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                               `record_no` varchar(64) NOT NULL COMMENT '信用流水编号',

                                               `user_id` bigint unsigned NOT NULL COMMENT '信用主体用户ID',
                                               `subject_role` tinyint NOT NULL DEFAULT '0' COMMENT '主体角色：0未知，1用户，2跑腿员',

                                               `rule_code` varchar(64) DEFAULT NULL COMMENT '触发的信用规则编码',

                                               `change_type` tinyint NOT NULL COMMENT '变更类型：1评价加分，2评价扣分，3申诉修正，4管理员调整',
                                               `change_score` int NOT NULL COMMENT '信用分变化值，可正可负',

                                               `before_score` int NOT NULL COMMENT '变更前信用分',
                                               `after_score` int NOT NULL COMMENT '变更后信用分',

                                               `biz_type` varchar(64) NOT NULL COMMENT '业务类型：ORDER_REVIEW、REVIEW_APPEAL、ADMIN_ADJUST',
                                               `biz_id` bigint unsigned DEFAULT NULL COMMENT '业务ID',
                                               `biz_no` varchar(64) DEFAULT NULL COMMENT '业务编号',

                                               `idempotent_key` varchar(255) NOT NULL COMMENT '业务幂等键',
                                               `request_id` varchar(64) DEFAULT NULL COMMENT '请求ID，前端或后台生成',

                                               `reason` varchar(500) DEFAULT NULL COMMENT '变更原因',
                                               `operator_type` tinyint NOT NULL DEFAULT '4' COMMENT '操作人类型：1用户，2跑腿员，3管理员，4系统',
                                               `operator_id` bigint unsigned NOT NULL DEFAULT '0' COMMENT '操作人ID',

                                               `extra_json` json DEFAULT NULL COMMENT '扩展信息JSON',

                                               `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                               `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                               `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                               `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                               `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除，流水原则上不删除',

                                               PRIMARY KEY (`id`),
                                               UNIQUE KEY `uk_record_no_deleted` (`record_no`, `deleted`),
                                               UNIQUE KEY `uk_idempotent_key_deleted` (`idempotent_key`, `deleted`),

                                               KEY `idx_user_time` (`user_id`, `create_time`),
                                               KEY `idx_biz` (`biz_type`, `biz_id`),
                                               KEY `idx_rule_time` (`rule_code`, `create_time`),
                                               KEY `idx_change_type_time` (`change_type`, `create_time`),
                                               KEY `idx_school_campus_time` (`school_id`, `campus_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='信用流水表';


-- =========================================================
-- 4. 订单评价表
-- =========================================================
CREATE TABLE IF NOT EXISTS `order_review` (
                                              `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                              `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                              `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                              `review_no` varchar(64) NOT NULL COMMENT '评价编号',

                                              `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                              `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                              `reviewer_id` bigint unsigned NOT NULL COMMENT '评价人用户ID',
                                              `reviewer_role` tinyint NOT NULL COMMENT '评价人角色：1用户，2跑腿员',

                                              `reviewee_id` bigint unsigned NOT NULL COMMENT '被评价人用户ID',
                                              `reviewee_role` tinyint NOT NULL COMMENT '被评价人角色：1用户，2跑腿员',

                                              `rating` tinyint NOT NULL COMMENT '评分：1-5',
                                              `content` varchar(1000) DEFAULT NULL COMMENT '评价内容',
                                              `tags_json` json DEFAULT NULL COMMENT '评价标签JSON数组',

                                              `anonymous_flag` tinyint NOT NULL DEFAULT '0' COMMENT '是否匿名：0否，1是',

                                              `visibility` tinyint NOT NULL DEFAULT '1' COMMENT '可见性：1可见，2管理员隐藏，3用户删除',
                                              `review_status` tinyint NOT NULL DEFAULT '1' COMMENT '评价状态：1正常，2申诉处理中，3申诉已处理',

                                              `credit_impact` int NOT NULL DEFAULT '0' COMMENT '本次评价产生的信用分影响',

                                              `editable_until` datetime(3) DEFAULT NULL COMMENT '可编辑/可申诉截止时间',
                                              `appeal_deadline` datetime(3) DEFAULT NULL COMMENT '申诉截止时间',

                                              `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                              `request_id` varchar(64) DEFAULT NULL COMMENT '评价请求ID',

                                              `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                              `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                              `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                              `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                              `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                              PRIMARY KEY (`id`),
                                              UNIQUE KEY `uk_review_no_deleted` (`review_no`, `deleted`),
                                              UNIQUE KEY `uk_order_reviewer_role_deleted` (`order_id`, `reviewer_role`, `deleted`),
                                              UNIQUE KEY `uk_reviewer_request_deleted` (`reviewer_id`, `request_id`, `deleted`),

                                              KEY `idx_order_id` (`order_id`),
                                              KEY `idx_order_no` (`order_no`),
                                              KEY `idx_reviewer_time` (`reviewer_id`, `create_time`),
                                              KEY `idx_reviewee_time` (`reviewee_id`, `create_time`),
                                              KEY `idx_runner_public` (`reviewee_role`, `reviewee_id`, `visibility`, `create_time`),
                                              KEY `idx_school_campus_time` (`school_id`, `campus_id`, `create_time`),
                                              KEY `idx_visibility_status` (`visibility`, `review_status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='订单评价表';


-- =========================================================
-- 5. 评价证据表
-- =========================================================
CREATE TABLE IF NOT EXISTS `review_evidence` (
                                                 `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                 `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                                 `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                                 `review_id` bigint unsigned NOT NULL COMMENT '评价ID',
                                                 `file_id` bigint unsigned NOT NULL COMMENT '文件ID，对应 file_resource.id',

                                                 `uploader_id` bigint unsigned NOT NULL COMMENT '上传人用户ID',
                                                 `evidence_type` tinyint NOT NULL DEFAULT '1' COMMENT '证据类型：1图片，2文件，3其他',
                                                 `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号',

                                                 `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                 `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                 `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                 `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                 `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                 PRIMARY KEY (`id`),
                                                 UNIQUE KEY `uk_review_file_deleted` (`review_id`, `file_id`, `deleted`),

                                                 KEY `idx_review_sort` (`review_id`, `sort_no`),
                                                 KEY `idx_file_id` (`file_id`),
                                                 KEY `idx_uploader_time` (`uploader_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评价证据表';


-- =========================================================
-- 6. 评价申诉表
--
-- active_key 设计：
-- 1. 未结束申诉：active_key = REVIEW:{reviewId}
-- 2. 已结束申诉：active_key = APPEAL:{appealNo}
--
-- 这样能做到：
-- 同一评价同时只能有一个未结束申诉；
-- 已结束后理论上仍可再次申诉，且不会被唯一键卡死。
-- =========================================================
CREATE TABLE IF NOT EXISTS `review_appeal` (
                                               `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                               `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                               `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                               `appeal_no` varchar(64) NOT NULL COMMENT '申诉编号',
                                               `active_key` varchar(128) NOT NULL COMMENT '活跃申诉唯一键，未结束时 REVIEW:{reviewId}',

                                               `review_id` bigint unsigned NOT NULL COMMENT '评价ID',
                                               `order_id` bigint unsigned NOT NULL COMMENT '订单ID',
                                               `order_no` varchar(64) NOT NULL COMMENT '订单编号',

                                               `appellant_id` bigint unsigned NOT NULL COMMENT '申诉人用户ID',
                                               `appellant_role` tinyint NOT NULL COMMENT '申诉人角色：1用户，2跑腿员',

                                               `reason_type` tinyint NOT NULL DEFAULT '1' COMMENT '申诉原因类型：1内容不实，2恶意差评，3证据不足，4其他',
                                               `reason` varchar(1000) NOT NULL COMMENT '申诉原因',

                                               `appeal_status` tinyint NOT NULL DEFAULT '0' COMMENT '申诉状态：0待处理，1处理中，2通过，3驳回，4取消',
                                               `decision` tinyint DEFAULT NULL COMMENT '处理决定：1维持评价，2隐藏评价，3修正信用，4隐藏并修正信用',

                                               `handle_result` varchar(1000) DEFAULT NULL COMMENT '处理结果说明',
                                               `credit_correction` int NOT NULL DEFAULT '0' COMMENT '信用修正分，可正可负',

                                               `handler_admin_id` bigint unsigned DEFAULT NULL COMMENT '处理管理员ID',
                                               `handle_time` datetime(3) DEFAULT NULL COMMENT '处理时间',

                                               `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                               `request_id` varchar(64) DEFAULT NULL COMMENT '申诉请求ID',

                                               `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                               `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                               `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                               `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                               `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                               PRIMARY KEY (`id`),
                                               UNIQUE KEY `uk_appeal_no_deleted` (`appeal_no`, `deleted`),
                                               UNIQUE KEY `uk_active_key_deleted` (`active_key`, `deleted`),
                                               UNIQUE KEY `uk_appellant_request_deleted` (`appellant_id`, `request_id`, `deleted`),

                                               KEY `idx_review_id` (`review_id`),
                                               KEY `idx_order_id` (`order_id`),
                                               KEY `idx_order_no` (`order_no`),
                                               KEY `idx_appellant_time` (`appellant_id`, `create_time`),
                                               KEY `idx_status_time` (`appeal_status`, `create_time`),
                                               KEY `idx_school_campus_status_time` (`school_id`, `campus_id`, `appeal_status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评价申诉表';


-- =========================================================
-- 7. 初始化信用规则
-- =========================================================
INSERT IGNORE INTO `credit_rule`
(
    `school_id`,
    `campus_id`,
    `rule_code`,
    `rule_name`,
    `scene`,
    `subject_role`,
    `min_rating`,
    `max_rating`,
    `change_score`,
    `daily_limit`,
    `rule_status`,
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
        'REVIEW_POSITIVE',
        '订单好评加分',
        'ORDER_REVIEW',
        0,
        4,
        5,
        3,
        NULL,
        1,
        '订单评价4-5分时，被评价方信用分增加3分',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    ),
    (
        1,
        1,
        'REVIEW_NEUTRAL',
        '订单中评不变更信用',
        'ORDER_REVIEW',
        0,
        3,
        3,
        0,
        NULL,
        1,
        '订单评价3分时，不变更信用分',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    ),
    (
        1,
        1,
        'REVIEW_NEGATIVE',
        '订单差评扣分',
        'ORDER_REVIEW',
        0,
        1,
        2,
        -3,
        NULL,
        1,
        '订单评价1-2分时，被评价方信用分扣3分',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    ),
    (
        1,
        1,
        'REVIEW_APPEAL_CORRECTION',
        '评价申诉信用修正',
        'REVIEW_APPEAL',
        0,
        NULL,
        NULL,
        0,
        NULL,
        1,
        '评价申诉通过后，由管理员根据事实填写信用修正分',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    ),
    (
        1,
        1,
        'ADMIN_MANUAL_ADJUST',
        '管理员人工调整信用分',
        'ADMIN_ADJUST',
        0,
        NULL,
        NULL,
        0,
        NULL,
        1,
        '管理员人工调整信用分，必须记录原因和操作日志',
        0,
        NOW(3),
        NOW(3),
        0,
        0,
        0
    );


-- =========================================================
-- 8. P03 管理端权限
--
-- 如果你的 admin_permission 字段和 P02 保持一致，本段可直接执行。
-- =========================================================

-- 8.1 顶级菜单：评价与信用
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
        'review-credit:manage',
        '评价与信用',
        1,
        0,
        '/review-credit',
        'review-credit/index',
        'Star',
        920,
        1,
        '评价、申诉、信用规则、信用流水管理',
        NOW(3),
        NOW(3),
        0,
        0,
        0
    );

-- 8.2 接口权限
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
            'credit:rule:query' AS permission_code,
            '查询信用规则' AS permission_name,
            3 AS permission_type,
            NULL AS path,
            NULL AS component,
            NULL AS icon,
            921 AS sort_no,
            1 AS permission_status,
            'GET /admin-api/v1/credit/rules' AS remark

        UNION ALL

        SELECT
            'credit:rule:update',
            '修改信用规则',
            3,
            NULL,
            NULL,
            NULL,
            922,
            1,
            'PUT /admin-api/v1/credit/rules/{ruleCode}'

        UNION ALL

        SELECT
            'credit:record:query',
            '查询信用流水',
            3,
            NULL,
            NULL,
            NULL,
            923,
            1,
            'GET /admin-api/v1/credit/records'

        UNION ALL

        SELECT
            'credit:adjust',
            '人工调整信用分',
            3,
            NULL,
            NULL,
            NULL,
            924,
            1,
            'POST /admin-api/v1/credit/adjustments'

        UNION ALL

        SELECT
            'review:query',
            '查询评价',
            3,
            NULL,
            NULL,
            NULL,
            925,
            1,
            'GET /admin-api/v1/reviews，GET /admin-api/v1/reviews/{reviewId}'

        UNION ALL

        SELECT
            'review:moderate',
            '修改评价可见性',
            3,
            NULL,
            NULL,
            NULL,
            926,
            1,
            'PATCH /admin-api/v1/reviews/{reviewId}/visibility'

        UNION ALL

        SELECT
            'review-appeal:query',
            '查询评价申诉',
            3,
            NULL,
            NULL,
            NULL,
            927,
            1,
            'GET /admin-api/v1/review-appeals'

        UNION ALL

        SELECT
            'review-appeal:handle',
            '处理评价申诉',
            3,
            NULL,
            NULL,
            NULL,
            928,
            1,
            'POST /admin-api/v1/review-appeals/{appealId}/handle'
    ) p
        JOIN `admin_permission` parent
             ON parent.permission_code = 'review-credit:manage'
                 AND parent.deleted = 0
WHERE NOT EXISTS (
    SELECT 1
    FROM `admin_permission` existed
    WHERE existed.permission_code = p.permission_code
      AND existed.deleted = 0
);


-- =========================================================
-- 9. 推荐角色授权
--
-- SUPER_ADMIN：全部
-- NORMAL_ADMIN：评价查询、评价申诉查询/处理、评价可见性、信用流水查询
-- FINANCE_ADMIN：信用规则查询、信用流水查询
-- =========================================================

-- 9.1 超级管理员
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
                                       'review-credit:manage',
                                       'credit:rule:query',
                                       'credit:rule:update',
                                       'credit:record:query',
                                       'credit:adjust',
                                       'review:query',
                                       'review:moderate',
                                       'review-appeal:query',
                                       'review-appeal:handle'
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

-- 9.2 普通管理员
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
                                       'review-credit:manage',
                                       'credit:record:query',
                                       'review:query',
                                       'review:moderate',
                                       'review-appeal:query',
                                       'review-appeal:handle'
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

-- 9.3 财务管理员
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
                                       'credit:rule:query',
                                       'credit:record:query'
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