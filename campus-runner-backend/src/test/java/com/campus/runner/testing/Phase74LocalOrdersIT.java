package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.sql.SQLException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.fasterxml.jackson.databind.ObjectMapper;

// Explicit -Dtest only. Service-level diagnostics, not part of the HTTP data set.
@Import(OrderIdempotencyIntegrationTest.Config.class)
class Phase74LocalOrdersIT extends IntegrationTestBase {
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @Autowired AppOrderService orders;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired ObjectMapper json;
    long number(String sql, Object... args) { return db.queryForObject(sql, Long.class, args); }

    @ParameterizedTest @ValueSource(ints={2,10,20})
    void independentOrders(int n) throws Exception {
        var users=new ArrayList<OrderFixture>();
        for(int i=0;i<n;i++) users.add(OrderFixture.prepare(db,tx,UUID.randomUUID().toString()));
        var pool=Executors.newFixedThreadPool(n);
        var ready=new CountDownLatch(n);
        var go=new CountDownLatch(1);
        var futures=new ArrayList<Future<OrderCreateVO>>();
        var errors=new ArrayList<Throwable>();
        long tasks=number("SELECT COUNT(*) FROM order_timeout_task");
        long events=number("SELECT COUNT(*) FROM outbox_event");
        try {
            for(var f:users) futures.add(pool.submit(() -> {
                ready.countDown();
                assertTrue(go.await(10,TimeUnit.SECONDS));
                return f.pendingOrder(orders);
            }));
            assertTrue(ready.await(10,TimeUnit.SECONDS));
            go.countDown();
            for(int i=0;i<n;i++){
                var f=users.get(i);
                try {
                    var result=futures.get(i).get(25,TimeUnit.SECONDS);
                    long id=result.getOrderId();
                    var body=db.queryForObject("SELECT response_body FROM idempotent_record WHERE idempotent_key=? AND process_status=1",String.class,f.key());
                    assertEquals(result,json.readValue(body,OrderCreateVO.class));
                    assertEquals(1,number("SELECT COUNT(*) FROM campus_order WHERE user_id=? AND request_id=?",f.user(),f.request()));
                    assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND used_order_id=? AND status=3 AND version=1",f.quote(),id));
                    assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=1",id));
                    assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE' AND aggregate_id=?",id));
                    assertEquals(1,number("""
                        SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id
                        AND e.aggregate_id=t.id WHERE t.order_id=? AND e.event_type='ORDER_TIMEOUT_CREATED'
                        """,id));
                    System.out.printf("LOCAL n=%d key=%s quote=%d order=%d verified%n",n,f.key(),f.quote(),id);
                } catch(ExecutionException e) {
                    errors.add(e.getCause());
                    for(Throwable c=e;c!=null;c=c.getCause()) if(c instanceof SQLException sql)
                        System.out.printf("LOCAL n=%d key=%s errno=%d%n",n,f.key(),sql.getErrorCode());
                    assertEquals(0,number("SELECT COUNT(*) FROM campus_order WHERE price_quote_id=?",f.quote()));
                    assertEquals(0,number("SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=?",f.key()));
                    assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND status=1 AND version=0 AND used_order_id IS NULL",f.quote()));
                }
            }
            long committed=n-errors.size();
            assertEquals(committed,number("SELECT COUNT(*) FROM order_timeout_task")-tasks);
            assertEquals(2*committed,number("SELECT COUNT(*) FROM outbox_event")-events);
            System.out.printf("LOCAL n=%d committed=%d failures=%d%n",n,committed,errors.size());
            if(!errors.isEmpty()) fail("Order creation failed",errors.getFirst());
        } finally {go.countDown();pool.shutdownNow();}
    }
}
