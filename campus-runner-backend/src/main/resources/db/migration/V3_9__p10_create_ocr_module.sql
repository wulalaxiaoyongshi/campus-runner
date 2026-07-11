-- =========================================================
-- V3_0_2__create_ocr_module.sql
-- OCR 识别任务模块
--
-- 包含：
-- 1. OCR 任务主表 ocr_job
-- 2. OCR 字段识别结果表 ocr_field
-- 3. OCR 人工复核日志表 ocr_review_log
-- 4. OCR 后台权限初始化
-- 5. OCR 权限分配给已有角色
--
-- 已知角色：
-- 1 SUPER_ADMIN 超级管理员
-- 2 NORMAL_ADMIN 普通管理员
-- 3 FINANCE_ADMIN 财务管理员
-- =========================================================


-- =========================================================
-- 1. OCR 任务主表
-- =========================================================
CREATE TABLE IF NOT EXISTS `ocr_job` (
                                         `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                         `school_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '学校ID',
                                         `campus_id` bigint unsigned NOT NULL DEFAULT '1' COMMENT '校区ID',

                                         `job_no` varchar(64) NOT NULL COMMENT 'OCR任务编号',
                                         `request_id` varchar(64) NOT NULL COMMENT '创建任务幂等请求ID',

                                         `ocr_type` varchar(32) NOT NULL COMMENT 'OCR类型：STUDENT_CARD/PICKUP_CODE/EXPRESS_WAYBILL/DELIVERY_PROOF/GENERAL_TEXT',
                                         `business_type` varchar(32) NOT NULL DEFAULT 'OTHER' COMMENT '业务类型：RUNNER_APPLICATION/ORDER_PICKUP/ORDER_DELIVERY/COMPLAINT/OTHER',
                                         `business_id` bigint unsigned DEFAULT NULL COMMENT '业务ID，例如跑腿员申请ID、订单ID、投诉ID',

                                         `file_id` bigint unsigned NOT NULL COMMENT '文件ID，对应 file_resource.id',
                                         `file_sha256` char(64) DEFAULT NULL COMMENT '文件SHA256快照',
                                         `duplicate_file_detected` tinyint NOT NULL DEFAULT '0' COMMENT '是否检测到重复文件：0否，1是',

                                         `submit_user_id` bigint unsigned NOT NULL COMMENT '提交人ID',
                                         `submit_user_type` tinyint NOT NULL DEFAULT '1' COMMENT '提交人类型：1小程序用户，2管理员',

                                         `job_status` varchar(32) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态：PENDING/PROCESSING/SUCCESS/FAILED/MANUAL_REVIEW/REJECTED',

                                         `quality_score` decimal(5,4) DEFAULT NULL COMMENT '识别质量分，0~1',
                                         `quality_issues_json` json DEFAULT NULL COMMENT '质量问题JSON数组',
                                         `risk_labels_json` json DEFAULT NULL COMMENT '风险标签JSON数组',

                                         `provider` varchar(64) DEFAULT NULL COMMENT 'OCR服务提供方，例如 mock/tencent/aliyun',
                                         `provider_request_id` varchar(128) DEFAULT NULL COMMENT '第三方OCR请求ID',
                                         `provider_raw_response` json DEFAULT NULL COMMENT '第三方OCR原始响应',

                                         `retry_count` int NOT NULL DEFAULT '0' COMMENT '重试次数',
                                         `max_retry_count` int NOT NULL DEFAULT '3' COMMENT '最大重试次数',
                                         `next_retry_time` datetime(3) DEFAULT NULL COMMENT '下次可重试时间',

                                         `error_code` varchar(64) DEFAULT NULL COMMENT '失败错误码',
                                         `error_message` varchar(1000) DEFAULT NULL COMMENT '失败错误信息',

                                         `start_time` datetime(3) DEFAULT NULL COMMENT '开始识别时间',
                                         `finish_time` datetime(3) DEFAULT NULL COMMENT '识别完成时间',

                                         `review_admin_id` bigint unsigned DEFAULT NULL COMMENT '最后复核管理员ID',
                                         `review_time` datetime(3) DEFAULT NULL COMMENT '最后复核时间',
                                         `review_remark` varchar(1000) DEFAULT NULL COMMENT '最后复核备注',

                                         `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',

                                         `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                         `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                         `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                         `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                         `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                         PRIMARY KEY (`id`),
                                         UNIQUE KEY `uk_job_no` (`job_no`),
                                         UNIQUE KEY `uk_submit_request_deleted` (`submit_user_type`, `submit_user_id`, `request_id`, `deleted`),
                                         KEY `idx_file_id` (`file_id`),
                                         KEY `idx_file_sha256` (`file_sha256`),
                                         KEY `idx_school_campus_status_time` (`school_id`, `campus_id`, `job_status`, `create_time`),
                                         KEY `idx_submit_user_time` (`submit_user_type`, `submit_user_id`, `create_time`),
                                         KEY `idx_business` (`business_type`, `business_id`),
                                         KEY `idx_ocr_type_status` (`ocr_type`, `job_status`),
                                         KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='OCR识别任务主表';


-- =========================================================
-- 2. OCR 字段识别结果表
-- =========================================================
CREATE TABLE IF NOT EXISTS `ocr_field` (
                                           `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                           `job_id` bigint unsigned NOT NULL COMMENT 'OCR任务ID，对应 ocr_job.id',

                                           `field_name` varchar(64) NOT NULL COMMENT '字段名，例如 studentName/studentNo/pickupCode',
                                           `field_label` varchar(64) NOT NULL COMMENT '字段中文名，例如 姓名/学号/取件码',

                                           `raw_value` varchar(1000) DEFAULT NULL COMMENT 'OCR原始识别值',
                                           `masked_value` varchar(1000) DEFAULT NULL COMMENT '脱敏后的展示值',
                                           `corrected_value` varchar(1000) DEFAULT NULL COMMENT '人工修正后的值',

                                           `confidence` decimal(5,4) DEFAULT NULL COMMENT '字段置信度，0~1',
                                           `bounding_box_json` json DEFAULT NULL COMMENT '识别框坐标JSON数组',
                                           `field_status` varchar(32) NOT NULL DEFAULT 'EXTRACTED' COMMENT '字段状态：EXTRACTED/MISSING/AMBIGUOUS/INVALID/CONFIRMED',
                                           `candidates_json` json DEFAULT NULL COMMENT '候选识别结果JSON',

                                           `verified` tinyint NOT NULL DEFAULT '0' COMMENT '是否已确认：0否，1是',
                                           `sort_no` int NOT NULL DEFAULT '0' COMMENT '排序号',

                                           `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                           `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                           `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                           `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                           `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                           PRIMARY KEY (`id`),
                                           UNIQUE KEY `uk_job_field_deleted` (`job_id`, `field_name`, `deleted`),
                                           KEY `idx_job_id` (`job_id`),
                                           KEY `idx_field_status` (`field_status`),
                                           KEY `idx_verified` (`verified`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='OCR字段识别结果表';


-- =========================================================
-- 3. OCR 人工复核日志表
-- =========================================================
CREATE TABLE IF NOT EXISTS `ocr_review_log` (
                                                `id` bigint unsigned NOT NULL AUTO_INCREMENT COMMENT '主键ID',
                                                `job_id` bigint unsigned NOT NULL COMMENT 'OCR任务ID，对应 ocr_job.id',
                                                `request_id` varchar(64) NOT NULL COMMENT '人工复核幂等请求ID',

                                                `review_admin_id` bigint unsigned NOT NULL COMMENT '复核管理员ID',
                                                `decision` varchar(32) NOT NULL COMMENT '复核决定：APPROVE/REJECT',

                                                `before_status` varchar(32) NOT NULL COMMENT '复核前任务状态',
                                                `after_status` varchar(32) NOT NULL COMMENT '复核后任务状态',

                                                `corrected_fields_json` json DEFAULT NULL COMMENT '人工修正字段JSON',
                                                `remark` varchar(1000) NOT NULL COMMENT '复核备注',
                                                `job_version` int NOT NULL DEFAULT '0' COMMENT '复核时任务版本号快照',

                                                `create_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                `update_time` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                `create_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '创建人ID',
                                                `update_user` bigint unsigned NOT NULL DEFAULT '0' COMMENT '更新人ID',
                                                `deleted` bigint unsigned NOT NULL DEFAULT '0' COMMENT '逻辑删除：0未删除',

                                                PRIMARY KEY (`id`),
                                                UNIQUE KEY `uk_job_request_deleted` (`job_id`, `request_id`, `deleted`),
                                                KEY `idx_job_id` (`job_id`),
                                                KEY `idx_review_admin_time` (`review_admin_id`, `create_time`),
                                                KEY `idx_decision` (`decision`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='OCR人工复核日志表';


-- =========================================================
-- 4. 初始化 OCR 后台权限
-- =========================================================
INSERT INTO `admin_permission`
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
    `create_user`,
    `update_user`,
    `deleted`
)
VALUES
    ('ocr:query', 'OCR任务查询', 3, 0, NULL, NULL, NULL, 8001, 1, '分页查询OCR任务、查询OCR任务详情', 0, 0, 0),
    ('ocr:review', 'OCR人工复核', 3, 0, NULL, NULL, NULL, 8002, 1, '人工复核OCR识别结果', 0, 0, 0),
    ('ocr:reprocess', 'OCR重新执行', 3, 0, NULL, NULL, NULL, 8003, 1, '后台重新执行OCR任务', 0, 0, 0),
    ('ocr:statistics', 'OCR统计指标', 3, 0, NULL, NULL, NULL, 8004, 1, '查询OCR统计指标', 0, 0, 0)
ON DUPLICATE KEY UPDATE
                     `permission_name` = VALUES(`permission_name`),
                     `permission_type` = VALUES(`permission_type`),
                     `sort_no` = VALUES(`sort_no`),
                     `permission_status` = VALUES(`permission_status`),
                     `remark` = VALUES(`remark`),
                     `update_user` = VALUES(`update_user`),
                     `update_time` = CURRENT_TIMESTAMP(3);


-- =========================================================
-- 5. 给超级管理员分配 OCR 全部权限
-- role_id = 1 SUPER_ADMIN
-- =========================================================
INSERT INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    1,
    p.id,
    0,
    0,
    0
FROM `admin_permission` p
WHERE p.deleted = 0
  AND p.permission_code IN (
                            'ocr:query',
                            'ocr:review',
                            'ocr:reprocess',
                            'ocr:statistics'
    )
ON DUPLICATE KEY UPDATE
                     `update_user` = VALUES(`update_user`),
                     `update_time` = CURRENT_TIMESTAMP(3);


-- =========================================================
-- 6. 给普通管理员分配 OCR 常用权限
-- role_id = 2 NORMAL_ADMIN
--
-- 普通管理员可以：
-- 1. 查看 OCR 任务
-- 2. 人工复核 OCR 结果
-- 3. 重新执行失败 OCR 任务
-- 4. 查看 OCR 统计
-- =========================================================
INSERT INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    2,
    p.id,
    0,
    0,
    0
FROM `admin_permission` p
WHERE p.deleted = 0
  AND p.permission_code IN (
                            'ocr:query',
                            'ocr:review',
                            'ocr:reprocess',
                            'ocr:statistics'
    )
ON DUPLICATE KEY UPDATE
                     `update_user` = VALUES(`update_user`),
                     `update_time` = CURRENT_TIMESTAMP(3);


-- =========================================================
-- 7. 给财务管理员分配 OCR 查询和统计权限
-- role_id = 3 FINANCE_ADMIN
--
-- 财务管理员不建议拥有人工复核和重新执行权限。
-- 只给查询和统计，方便查看凭证类识别数据。
-- =========================================================
INSERT INTO `admin_role_permission`
(
    `role_id`,
    `permission_id`,
    `create_user`,
    `update_user`,
    `deleted`
)
SELECT
    3,
    p.id,
    0,
    0,
    0
FROM `admin_permission` p
WHERE p.deleted = 0
  AND p.permission_code IN (
                            'ocr:query',
                            'ocr:statistics'
    )
ON DUPLICATE KEY UPDATE
                     `update_user` = VALUES(`update_user`),
                     `update_time` = CURRENT_TIMESTAMP(3);