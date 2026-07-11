-- =========================================================
-- P09 异常交易与风控模块
-- =========================================================
-- 覆盖接口：
-- 1. 风险名单 risk_blacklist
-- 2. 风控规则 risk_rule
-- 3. 风险事件 risk_event
-- 4. 风控案件 risk_case
-- 5. 风控案件日志 risk_case_log
-- 6. 风控申诉 risk_appeal
-- 7. 设备上下文 risk_device_context
-- =========================================================


-- =========================================================
-- 1. 风险名单表
-- =========================================================
DROP TABLE IF EXISTS risk_blacklist;

CREATE TABLE risk_blacklist (
                                id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                blacklist_no VARCHAR(64) NOT NULL COMMENT '风险名单编号',

                                subject_type TINYINT NOT NULL COMMENT '主体类型：1用户，2跑腿员，3设备，4手机号',
                                subject_id BIGINT UNSIGNED NULL COMMENT '主体ID，用户/跑腿员时可填',
                                subject_value VARCHAR(128) NOT NULL COMMENT '主体值：用户ID、跑腿员ID、设备指纹、手机号等',

                                user_id BIGINT UNSIGNED NULL COMMENT '关联用户ID',
                                runner_id BIGINT UNSIGNED NULL COMMENT '关联跑腿员用户ID',
                                device_fingerprint VARCHAR(128) NULL COMMENT '设备指纹',
                                phone VARCHAR(32) NULL COMMENT '手机号',

                                blacklist_level TINYINT NOT NULL DEFAULT 1 COMMENT '名单等级：1提醒，2限制，3封禁',
                                blacklist_status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1生效中，2已过期，3已移除',

                                reason_type VARCHAR(64) NULL COMMENT '原因类型',
                                reason_text VARCHAR(500) NOT NULL COMMENT '原因说明',

                                source_type TINYINT NOT NULL DEFAULT 1 COMMENT '来源：1后台添加，2系统规则，3风控案件',
                                source_case_id BIGINT UNSIGNED NULL COMMENT '来源风控案件ID',
                                source_event_id BIGINT UNSIGNED NULL COMMENT '来源风险事件ID',

                                effective_time DATETIME NOT NULL COMMENT '生效时间',
                                expire_time DATETIME NULL COMMENT '过期时间，NULL表示长期有效',

                                remove_user BIGINT UNSIGNED NULL COMMENT '移除管理员ID',
                                remove_time DATETIME NULL COMMENT '移除时间',
                                remove_reason VARCHAR(500) NULL COMMENT '移除原因',

    -- 只给生效名单写 active_key，例如 USER:1001、DEVICE:xxxx。
    -- 移除或过期时置 NULL。
    -- MySQL 唯一索引允许多个 NULL，所以可以防止同一主体重复生效。
                                active_key VARCHAR(190) NULL COMMENT '生效唯一键，用于防止同一主体重复加入有效名单',

                                version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                PRIMARY KEY (id),
                                UNIQUE KEY uk_risk_blacklist_no_deleted (blacklist_no, deleted),
                                UNIQUE KEY uk_risk_blacklist_active_key_deleted (active_key, deleted),

                                KEY idx_risk_blacklist_subject (subject_type, subject_value),
                                KEY idx_risk_blacklist_user (user_id),
                                KEY idx_risk_blacklist_runner (runner_id),
                                KEY idx_risk_blacklist_device (device_fingerprint),
                                KEY idx_risk_blacklist_status (blacklist_status),
                                KEY idx_risk_blacklist_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风险名单表';


-- =========================================================
-- 2. 风控规则表
-- =========================================================
DROP TABLE IF EXISTS risk_rule;

CREATE TABLE risk_rule (
                           id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                           school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                           campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                           rule_code VARCHAR(64) NOT NULL COMMENT '规则编码',
                           rule_name VARCHAR(128) NOT NULL COMMENT '规则名称',

                           rule_category VARCHAR(64) NOT NULL COMMENT '规则分类：ORDER、PAYMENT、DEVICE、ACCOUNT、COMPLAINT',
                           trigger_event_type VARCHAR(64) NOT NULL COMMENT '触发事件类型',

                           risk_level TINYINT NOT NULL DEFAULT 1 COMMENT '风险等级：1低，2中，3高，4严重',
                           risk_score INT NOT NULL DEFAULT 0 COMMENT '风险分值：0-100',

                           rule_status TINYINT NOT NULL DEFAULT 0 COMMENT '规则状态：0未启用，1启用，2停用',

                           condition_json JSON NOT NULL COMMENT '规则条件JSON',
                           action_json JSON NOT NULL COMMENT '规则动作JSON',

                           auto_create_case TINYINT NOT NULL DEFAULT 0 COMMENT '是否自动创建案件：0否，1是',
                           case_priority TINYINT NOT NULL DEFAULT 2 COMMENT '案件优先级：1低，2中，3高，4紧急',

                           remark VARCHAR(500) NULL COMMENT '备注',

                           version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                           create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                           update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                           create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                           update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                           deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                           PRIMARY KEY (id),
                           UNIQUE KEY uk_risk_rule_code_deleted (rule_code, deleted),

                           KEY idx_risk_rule_category (rule_category),
                           KEY idx_risk_rule_status (rule_status),
                           KEY idx_risk_rule_event_type (trigger_event_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风控规则表';


-- =========================================================
-- 3. 风险事件表
-- =========================================================
DROP TABLE IF EXISTS risk_event;

CREATE TABLE risk_event (
                            id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                            school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                            campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                            event_no VARCHAR(64) NOT NULL COMMENT '风险事件编号',

                            event_type VARCHAR(64) NOT NULL COMMENT '事件类型',
                            event_name VARCHAR(128) NOT NULL COMMENT '事件名称',

                            subject_type TINYINT NOT NULL COMMENT '风险主体类型：1用户，2跑腿员，3设备，4订单',
                            user_id BIGINT UNSIGNED NULL COMMENT '用户ID',
                            runner_id BIGINT UNSIGNED NULL COMMENT '跑腿员用户ID',

                            order_id BIGINT UNSIGNED NULL COMMENT '订单ID',
                            order_no VARCHAR(64) NULL COMMENT '订单编号',

                            payment_id BIGINT UNSIGNED NULL COMMENT '支付流水ID',
                            refund_id BIGINT UNSIGNED NULL COMMENT '退款流水ID',
                            complaint_id BIGINT UNSIGNED NULL COMMENT '投诉ID',

                            device_fingerprint VARCHAR(128) NULL COMMENT '设备指纹',
                            client_ip VARCHAR(64) NULL COMMENT '客户端IP',

                            risk_level TINYINT NOT NULL DEFAULT 1 COMMENT '风险等级：1低，2中，3高，4严重',
                            risk_score INT NOT NULL DEFAULT 0 COMMENT '风险分值：0-100',

                            rule_id BIGINT UNSIGNED NULL COMMENT '命中的规则ID',
                            rule_code VARCHAR(64) NULL COMMENT '命中的规则编码',
                            rule_name VARCHAR(128) NULL COMMENT '命中的规则名称',

                            event_status TINYINT NOT NULL DEFAULT 0 COMMENT '事件状态：0待处理，1已处理，2已忽略，3已生成案件',

                            case_id BIGINT UNSIGNED NULL COMMENT '关联风控案件ID',

                            event_content VARCHAR(1000) NOT NULL COMMENT '事件说明',
                            evidence_json JSON NULL COMMENT '证据JSON',

                            occur_time DATETIME NOT NULL COMMENT '发生时间',
                            process_time DATETIME NULL COMMENT '处理时间',

                            version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                            create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                            update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                            create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                            update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                            deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                            PRIMARY KEY (id),
                            UNIQUE KEY uk_risk_event_no_deleted (event_no, deleted),

                            KEY idx_risk_event_user (user_id),
                            KEY idx_risk_event_runner (runner_id),
                            KEY idx_risk_event_order (order_id),
                            KEY idx_risk_event_device (device_fingerprint),
                            KEY idx_risk_event_type (event_type),
                            KEY idx_risk_event_level (risk_level),
                            KEY idx_risk_event_status (event_status),
                            KEY idx_risk_event_occur_time (occur_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风险事件表';


-- =========================================================
-- 4. 风控案件表
-- =========================================================
DROP TABLE IF EXISTS risk_case;

CREATE TABLE risk_case (
                           id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                           school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                           campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                           case_no VARCHAR(64) NOT NULL COMMENT '风控案件编号',

                           source_event_id BIGINT UNSIGNED NULL COMMENT '来源风险事件ID',
                           source_event_no VARCHAR(64) NULL COMMENT '来源风险事件编号',

                           subject_type TINYINT NOT NULL COMMENT '风险主体类型：1用户，2跑腿员，3设备，4订单',
                           user_id BIGINT UNSIGNED NULL COMMENT '用户ID',
                           runner_id BIGINT UNSIGNED NULL COMMENT '跑腿员用户ID',

                           order_id BIGINT UNSIGNED NULL COMMENT '订单ID',
                           order_no VARCHAR(64) NULL COMMENT '订单编号',

                           device_fingerprint VARCHAR(128) NULL COMMENT '设备指纹',

                           case_title VARCHAR(128) NOT NULL COMMENT '案件标题',
                           case_desc VARCHAR(1000) NOT NULL COMMENT '案件描述',

                           risk_level TINYINT NOT NULL DEFAULT 1 COMMENT '风险等级：1低，2中，3高，4严重',
                           risk_score INT NOT NULL DEFAULT 0 COMMENT '风险分值：0-100',
                           case_priority TINYINT NOT NULL DEFAULT 2 COMMENT '案件优先级：1低，2中，3高，4紧急',

                           case_status TINYINT NOT NULL DEFAULT 0 COMMENT '案件状态：0待分派，1待处理，2处理中，3已处理，4已驳回，5已关闭',

                           assigned_admin_id BIGINT UNSIGNED NULL COMMENT '分派管理员ID',
                           assigned_time DATETIME NULL COMMENT '分派时间',

                           handle_admin_id BIGINT UNSIGNED NULL COMMENT '处理管理员ID',
                           handle_time DATETIME NULL COMMENT '处理时间',

                           handle_action VARCHAR(64) NULL COMMENT '处理动作：IGNORE、WARN、LIMIT、BLACKLIST、UNLIMIT、CLOSE',
                           handle_result VARCHAR(1000) NULL COMMENT '处理结果',

                           version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                           create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                           update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                           create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                           update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                           deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                           PRIMARY KEY (id),
                           UNIQUE KEY uk_risk_case_no_deleted (case_no, deleted),

                           KEY idx_risk_case_source_event (source_event_id),
                           KEY idx_risk_case_user (user_id),
                           KEY idx_risk_case_runner (runner_id),
                           KEY idx_risk_case_order (order_id),
                           KEY idx_risk_case_device (device_fingerprint),
                           KEY idx_risk_case_status (case_status),
                           KEY idx_risk_case_assigned_admin (assigned_admin_id),
                           KEY idx_risk_case_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风控案件表';


-- =========================================================
-- 5. 风控案件操作日志表
-- =========================================================
DROP TABLE IF EXISTS risk_case_log;

CREATE TABLE risk_case_log (
                               id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                               school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                               campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                               case_id BIGINT UNSIGNED NOT NULL COMMENT '风控案件ID',
                               case_no VARCHAR(64) NOT NULL COMMENT '风控案件编号',

                               action_type VARCHAR(64) NOT NULL COMMENT '动作类型：CREATE、ASSIGN、HANDLE、CLOSE、APPEAL',
                               from_status TINYINT NULL COMMENT '变更前状态',
                               to_status TINYINT NULL COMMENT '变更后状态',

                               operator_type TINYINT NOT NULL DEFAULT 3 COMMENT '操作人类型：1用户，2跑腿员，3管理员，4系统',
                               operator_id BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '操作人ID',

                               action_desc VARCHAR(500) NOT NULL COMMENT '动作说明',
                               action_detail JSON NULL COMMENT '动作详情JSON',

                               create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                               update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                               create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                               update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                               deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                               PRIMARY KEY (id),

                               KEY idx_risk_case_log_case (case_id),
                               KEY idx_risk_case_log_case_no (case_no),
                               KEY idx_risk_case_log_action (action_type),
                               KEY idx_risk_case_log_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风控案件日志表';


-- =========================================================
-- 6. 风控申诉表
-- =========================================================
DROP TABLE IF EXISTS risk_appeal;

CREATE TABLE risk_appeal (
                             id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                             school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                             campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                             appeal_no VARCHAR(64) NOT NULL COMMENT '申诉编号',
                             request_id VARCHAR(64) NOT NULL COMMENT '前端幂等请求ID',

                             user_id BIGINT UNSIGNED NOT NULL COMMENT '申诉用户ID',

                             risk_case_id BIGINT UNSIGNED NULL COMMENT '关联风控案件ID',
                             risk_case_no VARCHAR(64) NULL COMMENT '关联风控案件编号',

                             risk_event_id BIGINT UNSIGNED NULL COMMENT '关联风险事件ID',
                             risk_event_no VARCHAR(64) NULL COMMENT '关联风险事件编号',

                             appeal_type VARCHAR(64) NOT NULL COMMENT '申诉类型',
                             appeal_reason VARCHAR(1000) NOT NULL COMMENT '申诉原因',

                             evidence_file_ids JSON NULL COMMENT '证据文件ID列表JSON',

                             appeal_status TINYINT NOT NULL DEFAULT 0 COMMENT '申诉状态：0待处理，1处理中，2通过，3驳回，4关闭',

                             handle_admin_id BIGINT UNSIGNED NULL COMMENT '处理管理员ID',
                             handle_time DATETIME NULL COMMENT '处理时间',
                             handle_result VARCHAR(1000) NULL COMMENT '处理结果',

                             version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                             create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                             update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                             create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                             update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                             deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                             PRIMARY KEY (id),
                             UNIQUE KEY uk_risk_appeal_no_deleted (appeal_no, deleted),
                             UNIQUE KEY uk_risk_appeal_user_request_deleted (user_id, request_id, deleted),

                             KEY idx_risk_appeal_user (user_id),
                             KEY idx_risk_appeal_case (risk_case_id),
                             KEY idx_risk_appeal_event (risk_event_id),
                             KEY idx_risk_appeal_status (appeal_status),
                             KEY idx_risk_appeal_create_time (create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 风控申诉表';


-- =========================================================
-- 7. 设备上下文表
-- =========================================================
DROP TABLE IF EXISTS risk_device_context;

CREATE TABLE risk_device_context (
                                     id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                     school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                     campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                     context_no VARCHAR(64) NOT NULL COMMENT '设备上下文编号',
                                     request_id VARCHAR(64) NOT NULL COMMENT '前端幂等请求ID',

                                     user_id BIGINT UNSIGNED NOT NULL COMMENT '上报用户ID',

                                     device_fingerprint VARCHAR(128) NOT NULL COMMENT '设备指纹',
                                     device_model VARCHAR(128) NULL COMMENT '设备型号',
                                     system_version VARCHAR(64) NULL COMMENT '系统版本',
                                     app_version VARCHAR(64) NULL COMMENT '应用版本',
                                     platform VARCHAR(64) NULL COMMENT '平台：ios/android/devtools/web',
                                     network_type VARCHAR(64) NULL COMMENT '网络类型',

                                     client_ip VARCHAR(64) NULL COMMENT '客户端IP',

                                     latitude DECIMAL(10,7) NULL COMMENT '纬度',
                                     longitude DECIMAL(10,7) NULL COMMENT '经度',

                                     emulator_flag TINYINT NOT NULL DEFAULT 0 COMMENT '是否模拟器：0否，1是',
                                     proxy_flag TINYINT NOT NULL DEFAULT 0 COMMENT '是否代理网络：0否，1是',
                                     root_flag TINYINT NOT NULL DEFAULT 0 COMMENT '是否越狱/root：0否，1是',

                                     risk_score INT NOT NULL DEFAULT 0 COMMENT '设备风险分',
                                     risk_level TINYINT NOT NULL DEFAULT 1 COMMENT '设备风险等级：1低，2中，3高，4严重',

                                     raw_json JSON NULL COMMENT '原始上报JSON',

                                     report_time DATETIME NOT NULL COMMENT '上报时间',

                                     version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                                     create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
                                     update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
                                     create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                     update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                     deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除',

                                     PRIMARY KEY (id),
                                     UNIQUE KEY uk_risk_device_context_no_deleted (context_no, deleted),
                                     UNIQUE KEY uk_risk_device_context_request_deleted (user_id, request_id, deleted),

                                     KEY idx_risk_device_user (user_id),
                                     KEY idx_risk_device_fingerprint (device_fingerprint),
                                     KEY idx_risk_device_report_time (report_time),
                                     KEY idx_risk_device_level (risk_level)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='P09 设备上下文表';


-- =========================================================
-- 8. 初始化风控规则
-- =========================================================

INSERT INTO risk_rule (
    school_id,
    campus_id,
    rule_code,
    rule_name,
    rule_category,
    trigger_event_type,
    risk_level,
    risk_score,
    rule_status,
    condition_json,
    action_json,
    auto_create_case,
    case_priority,
    remark,
    version,
    create_user,
    update_user,
    deleted
) VALUES
      (
          1,
          1,
          'DEVICE_MULTI_ACCOUNT',
          '同设备多账号登录',
          'DEVICE',
          'DEVICE_CONTEXT_REPORTED',
          3,
          80,
          1,
          JSON_OBJECT(
                  'windowHours', 24,
                  'maxUserCount', 3
          ),
          JSON_OBJECT(
                  'createEvent', true,
                  'createCase', true,
                  'caseTitle', '同设备多账号风险'
          ),
          1,
          3,
          '同一设备在24小时内绑定或登录多个账号时触发',
          0,
          0,
          0,
          0
      ),
      (
          1,
          1,
          'ORDER_CANCEL_FREQUENT',
          '用户频繁取消订单',
          'ORDER',
          'ORDER_CANCELLED',
          2,
          60,
          1,
          JSON_OBJECT(
                  'windowHours', 24,
                  'maxCancelCount', 3
          ),
          JSON_OBJECT(
                  'createEvent', true,
                  'createCase', false
          ),
          0,
          2,
          '用户24小时内取消订单次数过多时触发',
          0,
          0,
          0,
          0
      ),
      (
          1,
          1,
          'COMPLAINT_FREQUENT',
          '投诉频率异常',
          'COMPLAINT',
          'COMPLAINT_CREATED',
          2,
          65,
          1,
          JSON_OBJECT(
                  'windowDays', 7,
                  'maxComplaintCount', 3
          ),
          JSON_OBJECT(
                  'createEvent', true,
                  'createCase', true
          ),
          1,
          2,
          '用户或跑腿员短期内投诉频率异常时触发',
          0,
          0,
          0,
          0
      ),
      (
          1,
          1,
          'PAYMENT_REFUND_ABNORMAL',
          '支付退款异常',
          'PAYMENT',
          'REFUND_CREATED',
          3,
          75,
          1,
          JSON_OBJECT(
                  'windowDays', 7,
                  'maxRefundCount', 3
          ),
          JSON_OBJECT(
                  'createEvent', true,
                  'createCase', true
          ),
          1,
          3,
          '短期内退款次数异常时触发',
          0,
          0,
          0,
          0
      );