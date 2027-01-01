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
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.timeout.service.OrderTimeoutTaskCreateService;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskCreateResultVO;

@Import(OrderIdempotencyIntegrationTest.Config.class)
class TimeoutCreationTest extends IntegrationTestBase {
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @Autowired AppOrderService orders;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired OrderTimeoutTaskMapper tasks;

    long pending() {
        return OrderFixture.prepare(db, tx, UUID.randomUUID().toString()).pendingOrder(orders).getOrderId();
    }
    long number(String sql, Object... args) { return db.queryForObject(sql, Long.class, args); }

    @Autowired CampusOrderMapper orderMapper;
    @Autowired OrderTimeoutTaskCreateService service;

    private OrderTimeoutTaskCreateResultVO create(CampusOrder order) {
        return service.createWaitPayTimeoutTask(order, order.getUserId());
    }

    // Fixture for the task entry point only. Clone the order snapshot, never its task or quote.
    private CampusOrder unbound() {
        var order = orderMapper.selectById(pending());
        order.setId(null);
        order.setOrderNo("TC"+UUID.randomUUID().toString().replace("-","").substring(0,20));
        order.setRequestId(UUID.randomUUID().toString());
        order.setPriceQuoteId(null);
        assertEquals(1,orderMapper.insert(order));
        return order;
    }

    private void unique(long order, long id) {
        assertEquals(1,number("SELECT COUNT(*) FROM order_timeout_task WHERE order_id=? AND deleted=0",order));
        assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ORDER_TIMEOUT_CREATED'",id));
        assertEquals(1,number("""
            SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id
            WHERE t.id=? AND t.order_id=? AND t.deleted=0 AND t.task_status=0 AND e.aggregate_id=t.id
            AND e.event_key=CONCAT('ORDER_TIMEOUT_TASK:',t.id) AND e.event_type='ORDER_TIMEOUT_CREATED'
            """,id,order));
    }

    @Test void tc03SameKeyCommit() throws Exception { compete(false); }
    @Test void tc04SameKeyRollback() throws Exception { compete(true); }
    private void compete(boolean rollback) throws Exception {
        var order = unbound();
        var pool = Executors.newFixedThreadPool(2);
        var holder = new CompletableFuture<Long>();
        var waiter = new CompletableFuture<Long>();
        var release = new CountDownLatch(1);
        try {
            var first = pool.submit(() -> tx.execute(s -> {
                var result = create(order);
                assertTrue(result.getCreated());
                holder.complete(number("""
                    SELECT DISTINCT l.engine_transaction_id FROM performance_schema.data_locks l
                    JOIN performance_schema.threads t ON t.thread_id=l.thread_id
                    WHERE t.processlist_id=CONNECTION_ID() AND l.object_schema=DATABASE()
                    AND l.object_name='order_timeout_task' AND l.lock_type='TABLE'
                    """));
                try { assertTrue(release.await(15,TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new IllegalStateException(e); }
                if (rollback) s.setRollbackOnly();
                return result;
            }));
            long blocker = holder.get(10,TimeUnit.SECONDS);
            var second = pool.submit(() -> tx.execute(s -> {
                waiter.complete(number("SELECT CONNECTION_ID()"));
                assertEquals(0,number("SELECT COUNT(*) FROM order_timeout_task WHERE order_id=?",order.getId()));
                var result = create(order);
                assertFalse(s.isRollbackOnly());
                return result;
            }));
            long connection = waiter.get(4,TimeUnit.SECONDS);
            long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(7);
            while (true) {
                var wait = db.queryForList("""
                    SELECT w.blocking_engine_transaction_id blocker,w.blocking_thread_id,q.processlist_id waiter,
                           l.engine_transaction_id,l.index_name,l.lock_mode,l.lock_status,l.lock_data
                    FROM performance_schema.data_lock_waits w
                    JOIN performance_schema.threads q ON q.thread_id=w.requesting_thread_id
                    JOIN performance_schema.data_locks l ON l.engine_lock_id=w.requesting_engine_lock_id
                    WHERE w.blocking_engine_transaction_id=? AND q.processlist_id=? AND l.object_schema=DATABASE()
                    AND l.object_name='order_timeout_task' AND l.index_name='uk_order_rule_deleted' AND l.lock_status='WAITING'
                    """,blocker,connection);
                if (!wait.isEmpty()) {
                    System.out.println("task rollback="+rollback+" waits="+wait);
                    break;
                }
                if(second.isDone()) second.get();
                if (System.nanoTime()>=deadline) fail("Missing InnoDB wait for "+blocker+" / "+connection+
                        db.queryForList("SELECT * FROM performance_schema.data_lock_waits")+
                        db.queryForList("SELECT * FROM performance_schema.data_locks WHERE lock_status='WAITING'"));
                TimeUnit.MILLISECONDS.sleep(20);
            }
            release.countDown();
            var a = first.get(10,TimeUnit.SECONDS);
            var b = second.get(10,TimeUnit.SECONDS);
            assertEquals(rollback,b.getCreated());
            assertFalse(b.getSkipped());
            if (rollback) {
                assertNotEquals(a.getTaskId(),b.getTaskId());
                assertEquals(0,number("SELECT COUNT(*) FROM outbox_event WHERE id=?",a.getOutboxEventId()));
                assertEquals(0,number("SELECT COUNT(*) FROM order_timeout_task WHERE id=?",a.getTaskId()));
            } else {
                assertEquals(a.getTaskId(),b.getTaskId());
                assertEquals(a.getOutboxEventId(),b.getOutboxEventId());
            }
            unique(order.getId(),b.getTaskId());
            System.out.printf("task rollback=%s first=%d final=%d event=%d%n",rollback,a.getTaskId(),b.getTaskId(),b.getOutboxEventId());
        } finally { release.countDown(); pool.shutdownNow(); }
    }

    @Test void tc05PreserveEveryState() {
        var order = orderMapper.selectById(pending());
        for (int status=0; status<=6; status++) {
            int code=status;
            tx.executeWithoutResult(s -> {
                db.update("UPDATE order_timeout_task SET task_status=? WHERE order_id=?",code,order.getId());
                var before=db.queryForMap("SELECT * FROM order_timeout_task WHERE order_id=?",order.getId());
                var result=create(order);
                assertFalse(result.getCreated());
                assertFalse(result.getSkipped());
                assertEquals(code,result.getTaskStatus());
                assertEquals(((Number)before.get("id")).longValue(),result.getTaskId());
                assertEquals(((Number)before.get("outbox_event_id")).longValue(),result.getOutboxEventId());
                assertEquals(before,db.queryForMap("SELECT * FROM order_timeout_task WHERE order_id=?",order.getId()));
                assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ORDER_TIMEOUT_CREATED'",result.getTaskId()));
                s.setRollbackOnly();
            });
        }
    }

    @Test void tc06Tombstone() {
        var order = orderMapper.selectById(pending());
        long old=number("SELECT id FROM order_timeout_task WHERE order_id=?",order.getId());
        assertEquals(1,db.update("UPDATE order_timeout_task SET deleted=UNIX_TIMESTAMP() WHERE id=?",old));
        var history=db.queryForMap("SELECT * FROM order_timeout_task WHERE id=?",old);
        var result=tx.execute(s -> create(order));
        assertTrue(result.getCreated());
        assertNotEquals(old,result.getTaskId());
        assertNotEquals(history.get("outbox_event_id").toString(),result.getOutboxEventId().toString());
        assertEquals(history,db.queryForMap("SELECT * FROM order_timeout_task WHERE id=?",old));
        unique(order.getId(),result.getTaskId());
    }
}
