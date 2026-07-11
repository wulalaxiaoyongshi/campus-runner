-- =========================================================
-- P06 智能定价规则版
-- 作用：
-- 1. pricing_rule：后台维护定价规则
-- 2. price_quote：用户下单前生成价格报价快照
-- 3. price_quote_component：报价明细组成
-- 4. campus_location_dict 增加经纬度，为距离计价做准备
-- 5. campus_order 增加报价引用，下单时绑定报价快照
-- =========================================================

-- =========================================================
-- 1. 地点表增加经纬度字段
-- =========================================================
ALTER TABLE campus_location_dict
    ADD COLUMN longitude DECIMAL(10,7) NULL COMMENT '经度' AFTER address_detail,
    ADD COLUMN latitude DECIMAL(10,7) NULL COMMENT '纬度' AFTER longitude,
    ADD COLUMN geohash VARCHAR(16) NULL COMMENT '地理编码，用于附近地点和距离检索' AFTER latitude;

CREATE INDEX idx_location_campus_status_geohash
    ON campus_location_dict (campus_id, location_status, geohash);

-- =========================================================
-- 2. 订单表增加报价字段
-- =========================================================
ALTER TABLE campus_order
    ADD COLUMN price_quote_id BIGINT UNSIGNED NULL COMMENT '价格报价ID' AFTER request_id,
    ADD COLUMN pricing_version VARCHAR(64) NULL COMMENT '定价规则版本快照' AFTER price_quote_id;

CREATE INDEX idx_order_price_quote_id
    ON campus_order (price_quote_id);

-- =========================================================
-- 3. 定价规则表
-- =========================================================
CREATE TABLE pricing_rule (
                              id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                              school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                              campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                              rule_code VARCHAR(64) NOT NULL COMMENT '规则编码',
                              rule_name VARCHAR(128) NOT NULL COMMENT '规则名称',

                              rule_type TINYINT NOT NULL COMMENT '规则类型：1基础价，2距离加价，3时间加价，4重量加价，5分类加价，6优惠',
                              priority INT NOT NULL DEFAULT 100 COMMENT '优先级，数值越小越先执行',

                              condition_json JSON NULL COMMENT '规则条件JSON，只能使用后端允许的字段和操作符',
                              calculation_type TINYINT NOT NULL COMMENT '计算方式：1固定金额，2每公里，3每公斤，4百分比',
                              calculation_value DECIMAL(18,4) NOT NULL DEFAULT 0.0000 COMMENT '计算值，按 calculation_type 解释',

                              min_amount DECIMAL(18,2) NULL COMMENT '本规则生效后的最低金额限制',
                              max_amount DECIMAL(18,2) NULL COMMENT '本规则生效后的最高金额限制',

                              enabled TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用：0禁用，1启用',
                              effective_start_time DATETIME(3) NULL COMMENT '生效开始时间',
                              effective_end_time DATETIME(3) NULL COMMENT '生效结束时间',

                              description VARCHAR(512) NULL COMMENT '规则说明',

                              version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                              create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                              update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                              create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                              update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                              deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，删除后写入时间戳',

                              PRIMARY KEY (id),
                              UNIQUE KEY uk_pricing_rule_code_deleted (rule_code, deleted),
                              KEY idx_pricing_rule_campus_enabled_priority (school_id, campus_id, enabled, priority),
                              KEY idx_pricing_rule_type_enabled (rule_type, enabled)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
    COMMENT = '定价规则表';

-- =========================================================
-- 4. 价格报价表
-- =========================================================
CREATE TABLE price_quote (
                             id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                             school_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '学校ID',
                             campus_id BIGINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '校区ID',

                             quote_no VARCHAR(64) NOT NULL COMMENT '报价编号',
                             request_id VARCHAR(64) NOT NULL COMMENT '客户端幂等请求ID',

                             user_id BIGINT UNSIGNED NOT NULL COMMENT '用户ID',
                             order_draft_id BIGINT UNSIGNED NULL COMMENT '智能下单草稿ID，P15使用，当前可为空',

                             category_id BIGINT UNSIGNED NOT NULL COMMENT '分类ID',
                             pickup_location_id BIGINT UNSIGNED NULL COMMENT '取件地点ID',
                             delivery_location_id BIGINT UNSIGNED NOT NULL COMMENT '送达地点ID',

                             distance_meters INT NULL COMMENT '取送距离，单位米',
                             weight_kg DECIMAL(10,2) NULL COMMENT '重量，单位kg',

                             base_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '基础金额',
                             total_amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '最终报价金额',
                             currency VARCHAR(16) NOT NULL DEFAULT 'CNY' COMMENT '币种',

                             status TINYINT NOT NULL DEFAULT 1 COMMENT '报价状态：1有效，2已过期，3已使用，4已取消',

                             rule_version VARCHAR(64) NOT NULL COMMENT '规则版本快照',
                             input_snapshot_json JSON NULL COMMENT '报价入参快照',
                             rule_snapshot_json JSON NULL COMMENT '命中规则快照',

                             expires_at DATETIME(3) NOT NULL COMMENT '报价过期时间',
                             used_order_id BIGINT UNSIGNED NULL COMMENT '使用该报价创建的订单ID',

                             version INT NOT NULL DEFAULT 0 COMMENT '乐观锁版本号',

                             create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                             update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                             create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                             update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                             deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，删除后写入时间戳',

                             PRIMARY KEY (id),
                             UNIQUE KEY uk_price_quote_no_deleted (quote_no, deleted),
                             UNIQUE KEY uk_price_quote_user_request_deleted (user_id, request_id, deleted),
                             KEY idx_price_quote_user_status_expire (user_id, status, expires_at),
                             KEY idx_price_quote_order (used_order_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
    COMMENT = '价格报价表';

-- =========================================================
-- 5. 报价组成明细表
-- =========================================================
CREATE TABLE price_quote_component (
                                       id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键ID',

                                       quote_id BIGINT UNSIGNED NOT NULL COMMENT '报价ID',

                                       component_type TINYINT NOT NULL COMMENT '组成类型：1基础费，2距离费，3时间费，4重量费，5分类费，6优惠，7最低价补足，8最高价限制',
                                       rule_id BIGINT UNSIGNED NULL COMMENT '命中的规则ID',
                                       rule_code VARCHAR(64) NULL COMMENT '命中的规则编码',

                                       amount DECIMAL(18,2) NOT NULL DEFAULT 0.00 COMMENT '金额，优惠可以为负数',
                                       description VARCHAR(255) NULL COMMENT '价格组成说明',
                                       sort_no INT NOT NULL DEFAULT 0 COMMENT '排序号',

                                       create_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) COMMENT '创建时间',
                                       update_time DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3) COMMENT '更新时间',
                                       create_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '创建人',
                                       update_user BIGINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '更新人',
                                       deleted BIGINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，删除后写入时间戳',

                                       PRIMARY KEY (id),
                                       KEY idx_price_quote_component_quote_sort (quote_id, sort_no),
                                       KEY idx_price_quote_component_rule (rule_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
    COMMENT = '价格报价组成明细表';