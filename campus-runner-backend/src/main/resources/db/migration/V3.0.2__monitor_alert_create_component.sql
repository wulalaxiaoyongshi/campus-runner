-- =========================================================
-- V3.0.2__monitor_alert_create_component.sql
-- 模块：P01 第三批：内部告警生成组件
--
-- 变更：
-- 1. business_alert 增加 alert_key，用于系统级告警去重。
-- 2. 增加唯一索引 uk_alert_key_deleted。
--
-- alert_no：给人看的编号，例如 AL747329842018590720。
-- alert_key：给系统去重的键，例如 ORDER_TIMEOUT:ORDER:10001。
-- =========================================================

ALTER TABLE `business_alert`
    ADD COLUMN `alert_key` varchar(128) NOT NULL COMMENT '告警去重键，例如 ORDER_TIMEOUT:ORDER:10001' AFTER `alert_no`;

ALTER TABLE `business_alert`
    ADD UNIQUE KEY `uk_alert_key_deleted` (`alert_key`, `deleted`);

ALTER TABLE `business_alert`
    ADD KEY `idx_alert_key` (`alert_key`);