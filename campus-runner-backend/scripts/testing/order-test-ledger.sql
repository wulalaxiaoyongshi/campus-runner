-- Synthetic users only. Restrict by request_id from the Maven log for a single round.
SELECT u.id AS user_id, o.request_id, o.id AS order_id, o.order_status, o.version,
       q.status AS quote_status, q.version AS quote_version, q.used_order_id,
       i.process_status, JSON_EXTRACT(i.response_body,'$.orderId') AS snapshot_order_id,
       (SELECT COUNT(*) FROM order_status_log WHERE order_id=o.id AND event_type=1) AS create_logs,
       (SELECT COUNT(*) FROM order_timeout_task WHERE order_id=o.id) AS timeout_tasks,
       (SELECT COUNT(*) FROM outbox_event WHERE aggregate_type='ORDER' AND aggregate_id=o.id
         AND event_type='ETA_ORDER_RECALCULATE') AS eta_events,
       (SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.aggregate_id=t.id
         WHERE t.order_id=o.id AND e.aggregate_type='ORDER_TIMEOUT_TASK'
           AND e.event_type='ORDER_TIMEOUT_CREATED') AS timeout_events,
       (SELECT COUNT(*) FROM payment_record WHERE order_id=o.id AND pay_status=1) AS payments,
       (SELECT COUNT(*) FROM order_fund_record WHERE order_id=o.id) AS funds
FROM sys_user u JOIN campus_order o ON o.user_id=u.id
JOIN price_quote q ON q.id=o.price_quote_id
LEFT JOIN idempotent_record i ON i.idempotent_key=CONCAT('APP_ORDER:CREATE:',u.id,':',o.request_id)
WHERE u.openid LIKE 'it-%'
ORDER BY o.id;
