-- =========================================================
-- P05 实时会话、WebSocket 与位置轨迹
-- Version: V3.0.6
--
-- 设计目标：
-- 1. 支撑订单用户与跑腿员实时聊天。
-- 2. 支撑 WebSocket 消息可靠落库。
-- 3. 支撑消息已读、撤回、后台审计。
-- 4. 支撑跑腿员实时位置上报、最新位置查询、轨迹查询。
-- 5. WebSocket ticket 使用 Redis，不建 MySQL 表。
-- =========================================================

-- =========================================================
-- 1. 实时会话表
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_conversation (
                                                     id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                     school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                     campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                     conversation_no VARCHAR(64) NOT NULL COMMENT '会话编号',
                                                     conversation_type VARCHAR(32) NOT NULL DEFAULT 'ORDER' COMMENT '会话类型：ORDER订单会话，AI_CUSTOMER_SERVICE智能客服，HUMAN_SERVICE人工客服',

                                                     order_id BIGINT UNSIGNED NULL COMMENT '订单ID',
                                                     order_no VARCHAR(64) NULL COMMENT '订单编号',

                                                     title VARCHAR(128) NOT NULL COMMENT '会话标题',

                                                     user_id BIGINT UNSIGNED NULL COMMENT '下单用户ID',
                                                     runner_id BIGINT UNSIGNED NULL COMMENT '跑腿员用户ID',

                                                     conversation_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '会话状态：ACTIVE正常，MUTED禁言，CLOSED关闭，ARCHIVED归档',
                                                     mute_reason VARCHAR(500) NULL COMMENT '禁言原因',
                                                     muted_by BIGINT UNSIGNED NULL COMMENT '禁言管理员ID',
                                                     muted_time DATETIME(3) NULL COMMENT '禁言时间',

                                                     last_message_id BIGINT UNSIGNED NULL COMMENT '最后一条消息ID',
                                                     last_message_no VARCHAR(64) NULL COMMENT '最后一条消息编号',
                                                     last_message_type VARCHAR(32) NULL COMMENT '最后一条消息类型',
                                                     last_message_preview VARCHAR(300) NULL COMMENT '最后一条消息预览',
                                                     last_message_time DATETIME(3) NULL COMMENT '最后消息时间',

                                                     user_unread_count INT NOT NULL DEFAULT 0 COMMENT '用户未读数',
                                                     runner_unread_count INT NOT NULL DEFAULT 0 COMMENT '跑腿员未读数',

                                                     version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',

                                                     create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                     update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                     create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                     update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                     deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，其他为删除时间戳',

                                                     PRIMARY KEY (id),

                                                     UNIQUE KEY uk_conversation_no_deleted (conversation_no, deleted),
                                                     UNIQUE KEY uk_order_conversation_deleted (conversation_type, order_id, deleted),

                                                     KEY idx_order_id (order_id),
                                                     KEY idx_user_time (user_id, last_message_time),
                                                     KEY idx_runner_time (runner_id, last_message_time),
                                                     KEY idx_status_time (conversation_status, last_message_time),
                                                     KEY idx_school_campus_time (school_id, campus_id, last_message_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='实时会话表';

-- =========================================================
-- 2. 会话参与人表
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_conversation_participant (
                                                                 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                                 conversation_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
                                                                 conversation_no VARCHAR(64) NOT NULL COMMENT '会话编号',

                                                                 participant_type VARCHAR(32) NOT NULL COMMENT '参与人类型：USER，RUNNER，ADMIN，SYSTEM',
                                                                 participant_id BIGINT UNSIGNED NOT NULL COMMENT '参与人ID',

                                                                 participant_name_snapshot VARCHAR(128) NULL COMMENT '参与人名称快照',
                                                                 avatar_url_snapshot VARCHAR(500) NULL COMMENT '头像快照',

                                                                 last_read_message_id BIGINT UNSIGNED NULL COMMENT '最后已读消息ID',
                                                                 last_read_message_no VARCHAR(64) NULL COMMENT '最后已读消息编号',
                                                                 last_read_time DATETIME(3) NULL COMMENT '最后已读时间',

                                                                 unread_count INT NOT NULL DEFAULT 0 COMMENT '未读数量',

                                                                 participant_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE' COMMENT '参与状态：ACTIVE正常，LEFT离开，MUTED禁言',

                                                                 create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                                 update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                                 create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                                 update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                                 deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                                 PRIMARY KEY (id),

                                                                 UNIQUE KEY uk_conversation_participant_deleted (
                                                                                                                 conversation_id,
                                                                                                                 participant_type,
                                                                                                                 participant_id,
                                                                                                                 deleted
                                                                     ),

                                                                 KEY idx_participant_time (participant_type, participant_id, update_time),
                                                                 KEY idx_conversation_id (conversation_id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='实时会话参与人表';

-- =========================================================
-- 3. 实时消息表
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_message (
                                                id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                message_no VARCHAR(64) NOT NULL COMMENT '消息编号',

                                                conversation_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
                                                conversation_no VARCHAR(64) NOT NULL COMMENT '会话编号',

                                                order_id BIGINT UNSIGNED NULL COMMENT '订单ID',
                                                order_no VARCHAR(64) NULL COMMENT '订单编号',

                                                sender_type VARCHAR(32) NOT NULL COMMENT '发送人类型：USER，RUNNER，ADMIN，SYSTEM',
                                                sender_id BIGINT UNSIGNED NOT NULL COMMENT '发送人ID',
                                                sender_name_snapshot VARCHAR(128) NULL COMMENT '发送人名称快照',
                                                sender_avatar_snapshot VARCHAR(500) NULL COMMENT '发送人头像快照',

                                                receiver_type VARCHAR(32) NULL COMMENT '接收人类型：USER，RUNNER，ADMIN，SYSTEM',
                                                receiver_id BIGINT UNSIGNED NULL COMMENT '接收人ID',

                                                message_type VARCHAR(32) NOT NULL COMMENT '消息类型：TEXT，IMAGE，FILE，LOCATION，ORDER_CARD，SYSTEM_NOTICE',

                                                content VARCHAR(2000) NULL COMMENT '文本内容或系统通知内容',

                                                file_id BIGINT UNSIGNED NULL COMMENT '文件ID',
                                                file_url VARCHAR(500) NULL COMMENT '文件访问URL快照',
                                                file_name VARCHAR(255) NULL COMMENT '文件名快照',

                                                longitude DECIMAL(10,6) NULL COMMENT '经度',
                                                latitude DECIMAL(10,6) NULL COMMENT '纬度',
                                                accuracy DECIMAL(10,2) NULL COMMENT '定位精度，单位米',
                                                location_name VARCHAR(255) NULL COMMENT '位置名称',

                                                client_message_id VARCHAR(128) NULL COMMENT '客户端消息ID，用于客户端去重',

                                                message_status VARCHAR(32) NOT NULL DEFAULT 'NORMAL' COMMENT '消息状态：NORMAL正常，RECALLED已撤回，DELETED已删除',

                                                audit_status VARCHAR(32) NOT NULL DEFAULT 'PASS' COMMENT '审核状态：PASS通过，SENSITIVE敏感，HIDDEN隐藏',

                                                recalled_time DATETIME(3) NULL COMMENT '撤回时间',
                                                recall_reason VARCHAR(500) NULL COMMENT '撤回原因',

                                                extra_json JSON NULL COMMENT '扩展JSON',

                                                create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                PRIMARY KEY (id),

                                                UNIQUE KEY uk_message_no_deleted (message_no, deleted),
                                                UNIQUE KEY uk_client_message_deleted (
                                                                                      conversation_id,
                                                                                      sender_type,
                                                                                      sender_id,
                                                                                      client_message_id,
                                                                                      deleted
                                                    ),

                                                KEY idx_conversation_time (conversation_id, create_time, id),
                                                KEY idx_order_time (order_id, create_time),
                                                KEY idx_sender_time (sender_type, sender_id, create_time),
                                                KEY idx_audit_status_time (audit_status, create_time),
                                                KEY idx_message_status_time (message_status, create_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='实时消息表';

-- =========================================================
-- 4. 消息已读位置表
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_message_read_state (
                                                           id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                           conversation_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
                                                           conversation_no VARCHAR(64) NOT NULL COMMENT '会话编号',

                                                           reader_type VARCHAR(32) NOT NULL COMMENT '已读人类型：USER，RUNNER，ADMIN',
                                                           reader_id BIGINT UNSIGNED NOT NULL COMMENT '已读人ID',

                                                           last_read_message_id BIGINT UNSIGNED NULL COMMENT '最后已读消息ID',
                                                           last_read_message_no VARCHAR(64) NULL COMMENT '最后已读消息编号',
                                                           last_read_time DATETIME(3) NULL COMMENT '最后已读时间',

                                                           create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                           update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                           create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                           update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                           deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                           PRIMARY KEY (id),

                                                           UNIQUE KEY uk_read_state_deleted (
                                                                                             conversation_id,
                                                                                             reader_type,
                                                                                             reader_id,
                                                                                             deleted
                                                               ),

                                                           KEY idx_reader_time (reader_type, reader_id, update_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='消息已读状态表';

-- =========================================================
-- 5. 用户在线状态表
-- Redis 负责实时在线状态，MySQL 负责最近一次状态快照。
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_user_presence (
                                                      id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                      user_type VARCHAR(32) NOT NULL COMMENT '用户类型：USER，RUNNER，ADMIN',
                                                      user_id BIGINT UNSIGNED NOT NULL COMMENT '用户ID',

                                                      presence_status VARCHAR(32) NOT NULL DEFAULT 'OFFLINE' COMMENT '在线状态：ONLINE，OFFLINE，AWAY，BUSY',

                                                      device_id VARCHAR(128) NULL COMMENT '设备ID',
                                                      client_type VARCHAR(64) NULL COMMENT '客户端类型：WECHAT_MINI_PROGRAM，ADMIN_WEB',

                                                      last_seen_time DATETIME(3) NULL COMMENT '最近在线时间',
                                                      expire_time DATETIME(3) NULL COMMENT '在线状态过期时间',

                                                      create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                      update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                      create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                      update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                      deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                      PRIMARY KEY (id),

                                                      UNIQUE KEY uk_user_presence_deleted (
                                                                                           user_type,
                                                                                           user_id,
                                                                                           deleted
                                                          ),

                                                      KEY idx_status_time (presence_status, last_seen_time),
                                                      KEY idx_client_type_time (client_type, last_seen_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='实时在线状态快照表';

-- =========================================================
-- 6. 跑腿员最新位置表
-- Redis 保存实时最新位置，MySQL 保存最新快照。
-- =========================================================
CREATE TABLE IF NOT EXISTS runner_location_latest (
                                                      id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                      school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                      campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                      order_id BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
                                                      order_no VARCHAR(64) NOT NULL COMMENT '订单编号',

                                                      runner_id BIGINT UNSIGNED NOT NULL COMMENT '跑腿员用户ID',

                                                      longitude DECIMAL(10,6) NOT NULL COMMENT '经度',
                                                      latitude DECIMAL(10,6) NOT NULL COMMENT '纬度',
                                                      accuracy DECIMAL(10,2) NULL COMMENT '定位精度，单位米',
                                                      speed DECIMAL(10,2) NULL COMMENT '速度，米/秒',
                                                      direction DECIMAL(10,2) NULL COMMENT '方向角',
                                                      altitude DECIMAL(10,2) NULL COMMENT '海拔',

                                                      report_time DATETIME(3) NOT NULL COMMENT '客户端上报时间',
                                                      track_id BIGINT UNSIGNED NULL COMMENT '对应轨迹点ID',

                                                      source_type VARCHAR(32) NOT NULL DEFAULT 'REST' COMMENT '来源：REST，WEBSOCKET',

                                                      version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本',

                                                      create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                      update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                      create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                      update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                      deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                      PRIMARY KEY (id),

                                                      UNIQUE KEY uk_order_latest_deleted (order_id, deleted),

                                                      KEY idx_runner_time (runner_id, report_time),
                                                      KEY idx_school_campus_time (school_id, campus_id, report_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='跑腿员订单最新位置表';

-- =========================================================
-- 7. 跑腿员位置轨迹表
-- =========================================================
CREATE TABLE IF NOT EXISTS runner_location_track (
                                                     id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                     school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                     campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                     order_id BIGINT UNSIGNED NOT NULL COMMENT '订单ID',
                                                     order_no VARCHAR(64) NOT NULL COMMENT '订单编号',

                                                     runner_id BIGINT UNSIGNED NOT NULL COMMENT '跑腿员用户ID',

                                                     request_id VARCHAR(64) NULL COMMENT '位置上报幂等请求ID',
                                                     client_seq BIGINT UNSIGNED NULL COMMENT '客户端位置序号',

                                                     longitude DECIMAL(10,6) NOT NULL COMMENT '经度',
                                                     latitude DECIMAL(10,6) NOT NULL COMMENT '纬度',
                                                     accuracy DECIMAL(10,2) NULL COMMENT '定位精度，单位米',
                                                     speed DECIMAL(10,2) NULL COMMENT '速度，米/秒',
                                                     direction DECIMAL(10,2) NULL COMMENT '方向角',
                                                     altitude DECIMAL(10,2) NULL COMMENT '海拔',

                                                     report_time DATETIME(3) NOT NULL COMMENT '客户端上报时间',
                                                     receive_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '服务端接收时间',

                                                     abnormal_flag TINYINT NOT NULL DEFAULT 0 COMMENT '是否异常点：0否，1是',
                                                     abnormal_reason VARCHAR(500) NULL COMMENT '异常原因',

                                                     source_type VARCHAR(32) NOT NULL DEFAULT 'REST' COMMENT '来源：REST，WEBSOCKET',

                                                     raw_json JSON NULL COMMENT '客户端原始上报内容',

                                                     create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                     update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                     create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                     update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                     deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                     PRIMARY KEY (id),

                                                     UNIQUE KEY uk_runner_request_deleted (
                                                                                           runner_id,
                                                                                           request_id,
                                                                                           deleted
                                                         ),

                                                     KEY idx_order_report_time (order_id, report_time, id),
                                                     KEY idx_runner_report_time (runner_id, report_time),
                                                     KEY idx_abnormal_time (abnormal_flag, report_time),
                                                     KEY idx_school_campus_time (school_id, campus_id, report_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='跑腿员位置轨迹表';

-- =========================================================
-- 8. 实时会话后台处置记录表
-- =========================================================
CREATE TABLE IF NOT EXISTS realtime_moderation_record (
                                                          id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                                          school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                                                          campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                                                          conversation_id BIGINT UNSIGNED NOT NULL COMMENT '会话ID',
                                                          conversation_no VARCHAR(64) NOT NULL COMMENT '会话编号',

                                                          message_id BIGINT UNSIGNED NULL COMMENT '被处置消息ID',
                                                          message_no VARCHAR(64) NULL COMMENT '被处置消息编号',

                                                          moderation_type VARCHAR(32) NOT NULL COMMENT '处置类型：MUTE，UNMUTE，CLOSE，HIDE_MESSAGE，RESTORE_MESSAGE，WARN',

                                                          before_status VARCHAR(32) NULL COMMENT '处置前状态',
                                                          after_status VARCHAR(32) NULL COMMENT '处置后状态',

                                                          reason VARCHAR(500) NOT NULL COMMENT '处置原因',

                                                          admin_id BIGINT UNSIGNED NOT NULL COMMENT '管理员ID',
                                                          admin_name_snapshot VARCHAR(128) NULL COMMENT '管理员名称快照',

                                                          snapshot_json JSON NULL COMMENT '处置快照',

                                                          create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                                          update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                                          create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                                          update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                                          deleted BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',

                                                          PRIMARY KEY (id),

                                                          KEY idx_conversation_time (conversation_id, create_time),
                                                          KEY idx_message_time (message_id, create_time),
                                                          KEY idx_admin_time (admin_id, create_time),
                                                          KEY idx_type_time (moderation_type, create_time),
                                                          KEY idx_school_campus_time (school_id, campus_id, create_time)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_0900_ai_ci
    COMMENT='实时会话后台处置记录表';