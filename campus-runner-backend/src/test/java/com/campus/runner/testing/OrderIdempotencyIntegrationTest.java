package com.campus.runner.testing;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.id.SnowflakeIdGenerator;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.dispatch.service.impl.DispatchRecommendationLifecycleServiceImpl;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.config.EtaProperties;
import com.campus.runner.modules.eta.outbox.EtaOutboxEventWriter;
import com.campus.runner.modules.eta.service.impl.EtaRecalculateEventServiceImpl;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.service.impl.AppOrderServiceImpl;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.timeout.service.impl.*;
import com.campus.runner.modules.timeout.support.TimeoutNoGenerator;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskCreateResultVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

@Import(OrderIdempotencyIntegrationTest.Config.class)
class OrderIdempotencyIntegrationTest extends IntegrationTestBase {
    @TestConfiguration
    @EnableAspectJAutoProxy
    @MapperScan(basePackages={"com.campus.runner.modules.order.mapper",
            "com.campus.runner.modules.category.mapper",
            "com.campus.runner.modules.location.mapper",
            "com.campus.runner.modules.user.mapper",
            "com.campus.runner.modules.wallet.mapper",
            "com.campus.runner.modules.runner.mapper",
            "com.campus.runner.modules.payment.mapper",
            "com.campus.runner.modules.eta.mapper",
            "com.campus.runner.modules.timeout.mapper",
            "com.campus.runner.modules.pricing.mapper",
            "com.campus.runner.modules.dispatch.mapper"})
    @Import({AfterTimeoutTask.class, AppOrderServiceImpl.class, OrderTimeoutTaskCreateServiceImpl.class, OutboxEventCreateServiceImpl.class,
            TimeoutNoGenerator.class, SnowflakeIdGenerator.class, EtaOutboxEventWriter.class, EtaProperties.class,
            EtaRecalculateEventServiceImpl.class, DispatchRecommendationLifecycleServiceImpl.class})
    static class Config {}
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @Autowired AppOrderService orders;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired ObjectMapper json;
    @Autowired AfterTimeoutTask hook;

    OrderFixture fixture() {return OrderFixture.prepare(db,tx,UUID.randomUUID().toString());}
    OrderCreateVO create(OrderFixture f) {return f.pendingOrder(orders);}
    long number(String sql,Object... args) {return db.queryForObject(sql,Long.class,args);}

    void committed(OrderFixture f, OrderCreateVO response) throws Exception {
        long id=response.getOrderId();
        assertEquals(f.user(),response.getUserId());
        assertEquals(1,number("SELECT COUNT(*) FROM campus_order WHERE user_id=? AND request_id=?",f.user(),f.request()));
        assertEquals(response.getOrderNo(),db.queryForObject("SELECT order_no FROM campus_order WHERE id=? AND price_quote_id=?",String.class,id,f.quote()));
        var snapshot=db.queryForObject("SELECT response_body FROM idempotent_record WHERE idempotent_key=? AND process_status=1",String.class,f.key());
        assertEquals(response,json.readValue(snapshot,OrderCreateVO.class));
        assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND used_order_id=? AND status=3 AND version=1",f.quote(),id));
        assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=1",id));
        long task=number("SELECT id FROM order_timeout_task WHERE order_id=?",id);
        assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE' AND aggregate_id=?",id));
        assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ORDER_TIMEOUT_CREATED' AND aggregate_id=?",task));
        assertEquals(1,number("SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id AND e.aggregate_id=t.id WHERE t.id=? AND e.event_type='ORDER_TIMEOUT_CREATED'",task));
        System.out.printf("verified key=%s order=%d quote=%d task=%d createLog=1 eta=1 timeoutEvent=1%n",f.key(),id,f.quote(),task);
    }
    static List<Integer> concurrencyLevels() {
        var levels = new ArrayList<>(List.of(2,10,50,100));
        for (int i=0; i<Integer.getInteger("order.extraRounds",0); i++) levels.addAll(List.of(10,50,100));
        return levels;
    }

    @ParameterizedTest
    @MethodSource("concurrencyLevels")
    void id02(int size) throws Exception {
        var f=fixture();
        var pool=Executors.newFixedThreadPool(size);
        var ready=new CountDownLatch(size);
        var start=new CountDownLatch(1);
        var stats=new TreeMap<String,Integer>();
        for(String k:List.of("success","business","deadlock","lockTimeout","poolTimeout","other")) stats.put(k,0);
        var responses=new ArrayList<OrderCreateVO>();
        long[] elapsed = new long[size];
        long released;
        try {
            var futures=new ArrayList<Future<OrderCreateVO>>();
            for(int i=0;i<size;i++) {
                final int index=i;
                futures.add(pool.submit(() -> {
                ready.countDown();
                await(start);
                long begin=System.nanoTime();
                try { return create(f); } finally { elapsed[index]=System.nanoTime()-begin; }
                }));
            }
            await(ready);
            released=System.nanoTime();
            start.countDown();
            for(var future:futures) {
                try {
                    responses.add(future.get(45,TimeUnit.SECONDS));
                    stats.merge("success",1,Integer::sum);
                } catch(ExecutionException failure) {
                    String type=classify(failure.getCause());
                    if(stats.get(type)==0) failure.getCause().printStackTrace();
                    stats.merge(type,1,Integer::sum);
                }
            }
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(45,TimeUnit.SECONDS));
        }
        long wall=System.nanoTime()-released;
        System.out.printf("ID02 threads=%d pool=4 key=%s counts=%s%n",size,f.key(),stats);
        assertFalse(responses.isEmpty());
        committed(f,responses.getFirst());
        assertTrue(responses.stream().allMatch(responses.getFirst()::equals));
        java.util.Arrays.sort(elapsed);
        System.out.printf(java.util.Locale.ROOT,
                "ROUND key=%s n=%d success=%d deadlock=%d failed=%d retry=0 business=%d lockTimeout=%d poolTimeout=%d other=%d duplicateOrders=0 duplicateEffects=0 wallMs=%.3f meanMs=%.3f p95Ms=%.3f%n",
                f.key(),size,responses.size(),stats.get("deadlock"),size-responses.size(),stats.get("business"),
                stats.get("lockTimeout"),stats.get("poolTimeout"),stats.get("other"),wall/1e6,
                java.util.Arrays.stream(elapsed).average().orElseThrow()/1e6,elapsed[(int)Math.ceil(.95*size)-1]/1e6);
        assertEquals(size,responses.size(),stats.toString());
    }
    static String classify(Throwable failure) {
        for(Throwable e=failure;e!=null;e=e.getCause()) {
            if(e instanceof SQLException sql) {
                if(sql.getErrorCode()==1213) return "deadlock";
                if(sql.getErrorCode()==1205) return "lockTimeout";
                if(sql instanceof SQLTransientConnectionException && sql.getMessage().contains("Connection is not available")) return "poolTimeout";
            }
        }
        // Identical valid requests have no expected business rejection.
        return "other";
    }
    static void await(CountDownLatch latch) throws InterruptedException {
        assertTrue(latch.await(20,TimeUnit.SECONDS),"Latch timed out");
    }
    @Test void id03() throws Exception {
        var f=fixture();
        var first=create(f);
        var original=db.queryForMap("SELECT * FROM idempotent_record WHERE idempotent_key=?",f.key());
        var originalOrder=db.queryForMap("SELECT * FROM campus_order WHERE id=?",first.getOrderId());
        long other=tx.execute(status -> OrderFixture.quote(db,f.user(),f.category(),f.pickup(),f.delivery()));
        var changed=f.dto();
        changed.setPriceQuoteId(other);
        var ex=assertThrows(BusinessException.class,
                () -> f.authenticated(() -> orders.createOrder(changed)));
        assertEquals("相同requestId的请求参数不一致",ex.getMessage());
        assertEquals(original,db.queryForMap("SELECT * FROM idempotent_record WHERE idempotent_key=?",f.key()));
        assertEquals(originalOrder,db.queryForMap("SELECT * FROM campus_order WHERE id=?",first.getOrderId()));
        assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND status=1 AND version=0 AND used_order_id IS NULL",other));
        committed(f,first);
    }
    @Test void id04() throws Exception {
        var a=fixture();
        var b=OrderFixture.prepare(db,tx,a.request());
        var first=create(a);
        var second=create(b);
        assertNotEquals(first.getOrderId(),second.getOrderId());
        assertNotEquals(a.key(),b.key());
        committed(a,first);
        committed(b,second);
    }
record Writes(long order,long task) {}
    Writes beforeRollback(OrderFixture f, OrderTimeoutTaskCreateResultVO result) {
        long id=result.getOrderId(), task=result.getTaskId();
        assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
        assertEquals(0,number("SELECT process_status FROM idempotent_record WHERE idempotent_key=?",f.key()));
        assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND used_order_id=? AND status=3 AND version=1",f.quote(),id));
        checkWrites(id,task,1);
        System.out.printf("BEFORE key=%s order=%d task=%d processing=1 quoteUsed=1 order/log/task/eta/timeoutEvent=1%n",f.key(),id,task);
        return new Writes(id,task);
    }
    void checkWrites(long id,long task,int expected) {
        assertEquals(expected,number("SELECT COUNT(*) FROM campus_order WHERE id=?",id));
        assertEquals(expected,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=?",id));
        assertEquals(expected,number("SELECT COUNT(*) FROM order_timeout_task WHERE order_id=?",id));
        assertEquals(expected,number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE' AND aggregate_id=?",id));
        assertEquals(expected,number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ORDER_TIMEOUT_CREATED' AND aggregate_id=?",task));
    }
    static class InjectedFailure extends RuntimeException {}
    void rollBack(OrderFixture f) {
        var captured=new AtomicReference<Writes>();
        assertThrows(InjectedFailure.class,() -> hook.during(result -> {
            captured.set(beforeRollback(f,result));
            throw new InjectedFailure();
        },() -> create(f)));
        var ids=captured.get();
        checkWrites(ids.order(),ids.task(),0);
        assertEquals(0,number("SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=?",f.key()));
        assertEquals(1,number("SELECT COUNT(*) FROM price_quote WHERE id=? AND status=1 AND used_order_id IS NULL AND version=0",f.quote()));
        System.out.printf("AFTER key=%s order=%d task=%d placeholder/order/log/task/eta/timeoutEvent=0 quoteVersion=0%n",f.key(),ids.order(),ids.task());
    }
    @Test void id05() { rollBack(fixture()); }
    @Test void id06() throws Exception {
        var f=fixture();
        rollBack(f);
        committed(f,create(f));
    }
    @Test void id07() throws Exception {
        var f=fixture();
        create(f);
        String snapshot=db.queryForObject("SELECT response_body FROM idempotent_record WHERE idempotent_key=?",String.class,f.key());
        var replay=create(f);
        assertEquals(json.readValue(snapshot,OrderCreateVO.class),replay);
        committed(f,replay);
    }
    @Test void id08() throws Exception {
        var f=fixture();
        var order=create(f);
        committed(f,order);
        long id=order.getOrderId();
        var first=f.pay(orders,id);
        var original=db.queryForMap("SELECT * FROM campus_order WHERE id=?",id);
        var payment=db.queryForMap("SELECT * FROM payment_record WHERE order_id=?",id);
        var fund=db.queryForMap("SELECT * FROM order_fund_record WHERE order_id=?",id);
        var second=f.pay(orders,id);
        assertEquals(first.getPaymentId(),second.getPaymentId());
        assertEquals(first.getPayNo(),second.getPayNo());
        assertEquals(original,db.queryForMap("SELECT * FROM campus_order WHERE id=?",id));
        assertEquals(payment,db.queryForMap("SELECT * FROM payment_record WHERE order_id=?",id));
        assertEquals(fund,db.queryForMap("SELECT * FROM order_fund_record WHERE order_id=?",id));
        assertEquals(1,number("SELECT COUNT(*) FROM campus_order WHERE id=? AND order_status=1 AND pay_status=1 AND fund_status=1 AND version=1",id));
        assertEquals(1,number("SELECT COUNT(*) FROM order_fund_record WHERE order_id=? AND fund_status=1",id));
        assertEquals(1,number("SELECT COUNT(*) FROM payment_record WHERE order_id=? AND pay_status=1 AND pay_amount=?",id,order.getOrderAmount()));
        assertEquals(2,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=?",id));
        assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=2",id));
        assertEquals(2,number("SELECT COUNT(*) FROM idempotent_record WHERE biz_type=2 AND biz_id=? AND process_status=1",id));
        System.out.printf("ID08 order=%d payment=%d payments=1 funds=1 payLog=1 version=1 successKeys=2%n",id,first.getPaymentId());
    }
@Test void id09() throws Exception {
        var f=fixture();
        var paused=new CountDownLatch(1);
        var release=new CountDownLatch(1);
        var firstConn=new AtomicLong();
        var firstTrx=new AtomicLong();
        var secondConn=new CompletableFuture<Long>();
        var old=new AtomicReference<Writes>();
        var pool=Executors.newFixedThreadPool(2);
        try {
            var first=pool.submit(() -> hook.during(result -> {
                old.set(beforeRollback(f,result));
                firstConn.set(number("SELECT CONNECTION_ID()"));
                firstTrx.set(number("""
                        SELECT DISTINCT l.engine_transaction_id FROM performance_schema.data_locks l
                        JOIN performance_schema.threads t ON t.thread_id=l.thread_id
                        WHERE t.processlist_id=CONNECTION_ID() AND l.object_schema=DATABASE()
                        AND l.object_name='idempotent_record' AND l.lock_type='TABLE'
                        """));
                paused.countDown();
                try { await(release); } catch(InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(ex);
                }
                throw new InjectedFailure();
            },() -> create(f)));
            await(paused);
            var second=pool.submit(() -> tx.execute(status -> {
                secondConn.complete(number("SELECT CONNECTION_ID()"));
                return create(f);
            }));
            long waiter=secondConn.get(5,TimeUnit.SECONDS);
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
            boolean seen=false;
            while(System.nanoTime()<deadline) {
                if(second.isDone()) fail("Duplicate finished before lock observation: "+second.get());
                var edges=db.queryForList("""
                        SELECT t.processlist_id AS waiter,w.blocking_engine_transaction_id AS blockerTrx,l.index_name,l.lock_mode,l.lock_status
                        FROM performance_schema.data_lock_waits w
                        JOIN performance_schema.data_locks l ON l.engine_lock_id=w.requesting_engine_lock_id
                        JOIN performance_schema.threads t ON t.thread_id=w.requesting_thread_id
                        WHERE l.object_schema=DATABASE() AND l.object_name='idempotent_record'
                          AND l.index_name='uk_idempotent_key' AND l.lock_status='WAITING'
                          AND t.processlist_id=? AND w.blocking_engine_transaction_id=?
                        """,waiter,firstTrx.get());
                if(!edges.isEmpty()) {
                    System.out.printf("ID09 key=%s firstConnection=%d firstTrx=%d observed=%s%n",f.key(),firstConn.get(),firstTrx.get(),edges);
                    seen=true;
                    break;
                }
                Thread.sleep(20);
            }
            if (!seen) {
                System.out.printf("ID09 diagnostic waiter=%d blocker=%d edges=%s locks=%s%n",waiter,firstConn.get(),
                        db.queryForList("SELECT requesting_thread_id,blocking_thread_id,requesting_engine_lock_id FROM performance_schema.data_lock_waits"),
                        db.queryForList("SELECT thread_id,object_name,index_name,lock_mode,lock_status FROM performance_schema.data_locks WHERE object_schema=DATABASE() AND lock_status='WAITING'"));
            }
            assertTrue(seen,"No matching InnoDB lock wait observed");
            release.countDown();
            var failure=assertThrows(ExecutionException.class,
                    () -> first.get(10,TimeUnit.SECONDS));
            assertInstanceOf(InjectedFailure.class,failure.getCause());
            var winner=second.get(10,TimeUnit.SECONDS);
            assertNotEquals(old.get().order(),winner.getOrderId());
            checkWrites(old.get().order(),old.get().task(),0);
            committed(f,winner);
        } finally {
            release.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(25,TimeUnit.SECONDS));
        }
    }
    @Test void id01() throws Exception {
        var f=fixture();
        var first=create(f);
        assertEquals(first,create(f));
        committed(f,first);
    }
}
