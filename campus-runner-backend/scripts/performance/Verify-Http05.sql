-- Set @order_id, @owner_id, @winner_id, @loser_id, @winner_request,
-- @winner_before and @loser_before on the independent performance connection.
-- Expect one row, with every assertion equal to 1.
START TRANSACTION READ ONLY;
SELECT o.id AS order_id,
       o.runner_id AS runner_id,
       (o.user_id=@owner_id AND o.runner_id=@winner_id AND o.version=2
        AND o.order_status=2 AND o.pay_status=1 AND o.fund_status=1
        AND o.accept_time IS NOT NULL) AS accepted,
       (SELECT COUNT(*)=1 FROM campus_order
        WHERE user_id=o.user_id AND request_id=o.request_id AND deleted=0) AS single_order,
       (SELECT COUNT(*)=1 FROM price_quote
        WHERE id=o.price_quote_id AND used_order_id=o.id AND status=3 AND version=1) AS used_quote,
       (SELECT COUNT(*)=1 AND SUM(pay_status=1 AND user_id=o.user_id AND pay_amount=o.order_amount
                                   AND success_key=o.order_no)=1
        FROM payment_record WHERE order_id=o.id) AS single_payment,
       (SELECT COUNT(*)=1 AND SUM(runner_id=@winner_id AND user_id=o.user_id
                                   AND fund_status=1 AND version=1 AND frozen_amount=o.order_amount)=1
        FROM order_fund_record WHERE order_id=o.id) AS matching_funds,
       (SELECT COUNT(*)=1 AND SUM(operator_type=2 AND operator_id=@winner_id
                                   AND from_status=1 AND to_status=2)=1
        FROM order_status_log WHERE order_id=o.id AND event_type=3) AS single_accept_log,
       (SELECT COUNT(*)=1 AND SUM(process_status=1 AND deleted=0
                 AND idempotent_key=CONCAT('RUNNER_ORDER:ACCEPT:',@winner_id,':',o.id,':',@winner_request)
                 AND response_body->>'$.orderId'=CAST(o.id AS CHAR)
                 AND response_body->>'$.runnerId'=CAST(@winner_id AS CHAR)
                 AND response_body->>'$.orderStatus'='2')=1
        FROM idempotent_record WHERE biz_id=o.id
          AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%') AS winner_only_snapshot,
       (SELECT COUNT(*)=2 AND SUM(p.user_id=@winner_id AND p.total_orders=@winner_before+1
                                  AND r.recommend_status=3 AND r.version=1)=1
                          AND SUM(p.user_id=@loser_id AND p.total_orders=@loser_before
                                  AND r.recommend_status=4 AND r.version=1)=1
        FROM runner_profile p JOIN runner_order_recommendation r ON r.runner_id=p.user_id
        WHERE r.order_id=o.id AND p.user_id IN (@winner_id,@loser_id)) AS correct_participants,
       (SELECT COUNT(*)=1 AND SUM(event_payload->>'$.operatorId'=CAST(@winner_id AS CHAR))=1
        FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE'
          AND aggregate_id=o.id AND event_payload->>'$.triggerType'='ORDER_ACCEPTED') AS single_accept_eta,
       (SELECT COUNT(*)=1 AND SUM(e.id=t.outbox_event_id)=1
        FROM order_timeout_task t LEFT JOIN outbox_event e
          ON e.aggregate_id=t.id AND e.event_type='ORDER_TIMEOUT_CREATED'
        WHERE t.order_id=o.id) AS timeout_link
FROM campus_order o
WHERE DATABASE()='campus_runner_perf' AND o.id=@order_id AND @winner_id<>@loser_id;
COMMIT;
