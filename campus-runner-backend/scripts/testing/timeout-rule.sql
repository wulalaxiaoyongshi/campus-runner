-- Seed only the published wait-pay policy (V3.0.3). Preserve an existing rule.
INSERT INTO order_timeout_rule
(school_id,campus_id,rule_code,rule_name,trigger_order_status,trigger_pay_status,
 trigger_fund_status,timeout_minutes,timeout_action,rule_status,mq_topic,mq_tag,
 max_retry_count,version,create_time,update_time,create_user,update_user,deleted)
SELECT 1,1,'WAIT_PAY_AUTO_CLOSE','待支付订单超时自动关闭',0,0,0,15,1,1,
       'campus_runner_order_timeout','ORDER_WAIT_PAY_TIMEOUT',5,0,NOW(3),NOW(3),0,0,0
WHERE NOT EXISTS (SELECT 1 FROM order_timeout_rule WHERE rule_code='WAIT_PAY_AUTO_CLOSE' AND deleted=0);
