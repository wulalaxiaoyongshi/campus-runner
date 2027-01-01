-- Includes historical smoke and all setup rows. Run only on the identified A0 database.
START TRANSACTION READ ONLY;
SELECT 'instance',DATABASE(),@@server_uuid,@@transaction_isolation;
SELECT 'states',order_status,pay_status,fund_status,COUNT(*) FROM campus_order GROUP BY order_status,pay_status,fund_status;
SELECT 'pending_outbox',COUNT(*),SUM(event_status=0),SUM(OCTET_LENGTH(event_payload)) FROM outbox_event;
SELECT 'duplicate_user_requests', COUNT(*) FROM (
    SELECT user_id,request_id FROM campus_order GROUP BY user_id,request_id HAVING COUNT(*)>1
) x;
SELECT 'quote_or_creation_mismatch',COUNT(*) FROM campus_order o
WHERE NOT EXISTS(SELECT 1 FROM price_quote q WHERE q.id=o.price_quote_id AND q.used_order_id=o.id AND q.user_id=o.user_id AND q.status=3 AND q.version=1)
 OR NOT EXISTS(SELECT 1 FROM idempotent_record i WHERE i.idempotent_key=CONCAT('APP_ORDER:CREATE:',o.user_id,':',o.request_id)
    AND i.process_status=1 AND i.response_body->>'$.orderId'=CAST(o.id AS CHAR))
 OR (SELECT COUNT(*) FROM order_status_log l WHERE l.order_id=o.id AND l.event_type=1)<>1;
SELECT 'payment_or_funds_mismatch',COUNT(*) FROM campus_order o
WHERE (SELECT COUNT(*) FROM payment_record p WHERE p.order_id=o.id)<>(o.order_status>0)
 OR (SELECT COUNT(*) FROM payment_record p WHERE p.order_id=o.id AND p.pay_status=1 AND p.pay_amount=o.order_amount AND p.user_id=o.user_id)<>(o.order_status>0)
 OR (SELECT COUNT(*) FROM order_fund_record f WHERE f.order_id=o.id)<>(o.order_status>0)
 OR (SELECT COUNT(*) FROM order_fund_record f WHERE f.order_id=o.id AND f.runner_id<=>o.runner_id AND f.user_id=o.user_id
   AND f.frozen_amount=o.order_amount AND f.fund_status=1 AND f.version=(o.order_status=2))<>(o.order_status>0)
 OR (SELECT COUNT(*) FROM idempotent_record WHERE biz_id=o.id AND idempotent_key LIKE 'APP_ORDER:MOCK_PAY:%' AND process_status=1)<>(o.order_status>0);
SELECT 'accept_mismatch',COUNT(*) FROM campus_order o
WHERE (o.runner_id IS NOT NULL)<>(o.order_status=2) OR o.version<>o.order_status
 OR (SELECT COUNT(*) FROM order_status_log WHERE order_id=o.id AND event_type=3)<>(o.order_status=2)
 OR (SELECT COUNT(*) FROM order_status_log WHERE order_id=o.id AND event_type=3 AND operator_id=o.runner_id AND from_status=1 AND to_status=2)<>(o.order_status=2)
 OR (SELECT COUNT(*) FROM idempotent_record WHERE biz_id=o.id AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%')<>(o.order_status=2)
 OR (SELECT COUNT(*) FROM idempotent_record WHERE biz_id=o.id AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'
        AND response_body->>'$.runnerId'=CAST(o.runner_id AS CHAR) AND process_status=1)<>(o.order_status=2);
SELECT 'stats_mismatch',COUNT(*) FROM runner_profile p WHERE total_orders<>(SELECT COUNT(*) FROM campus_order WHERE runner_id=p.user_id);
SELECT 'events_mismatch',COUNT(*) FROM campus_order o
WHERE (SELECT COUNT(*) FROM order_timeout_task t LEFT JOIN outbox_event e ON e.aggregate_id=t.id AND e.event_type='ORDER_TIMEOUT_CREATED'
    WHERE t.order_id=o.id AND t.outbox_event_id=e.id)<>1
 OR (SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=o.id AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_ACCEPTED')<>(o.order_status=2)
 OR (SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=o.id AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_CREATED')<>1;
SELECT 'non_success_idempotency',COUNT(*) FROM idempotent_record WHERE process_status<>1;
SELECT 'table_estimated_allocated_bytes',SUM(data_length+index_length) FROM information_schema.tables WHERE table_schema=DATABASE();
COMMIT;
