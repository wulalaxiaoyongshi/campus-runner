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
import java.sql.SQLException;
import org.springframework.dao.DuplicateKeyException;

@Import(OrderIdempotencyIntegrationTest.Config.class)
class TimeoutInsertControlTest extends IntegrationTestBase {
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

    @Test void tc01OriginalGap() throws Exception { tail(true); }
    @Test void tc02InsertOnly() throws Exception { tail(false); }

    // Mechanism only. Both synthetic tail inserts roll back, even the survivor.
    private void tail(boolean legacy) throws Exception {
        long seed = number("SELECT id FROM order_timeout_task WHERE order_id=?", pending());
        long tail = number("SELECT MAX(order_id) FROM order_timeout_task");
        var ready = new CountDownLatch(2);
        var go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var calls = new java.util.ArrayList<Future<Integer>>();
            for (long id : new long[]{tail+1, tail+2}) {
                calls.add(pool.submit(() -> {
                    try {
                        return tx.execute(s -> {
                            var task = tasks.selectById(seed);
                            task.setId(null);
                            task.setTaskNo(UUID.randomUUID().toString());
                            task.setOutboxEventId(null);
                            task.setOrderId(id);
                            if (legacy) assertTrue(db.queryForList("""
                                SELECT * FROM order_timeout_task WHERE order_id=? AND rule_code=?
                                AND deleted=0 LIMIT 1 FOR UPDATE
                                """, id, task.getRuleCode()).isEmpty());
                            System.out.printf("tail legacy=%s conn=%d order=%d%n",legacy,number("SELECT CONNECTION_ID()"),id);
                            ready.countDown();
                            try { assertTrue(go.await(10,TimeUnit.SECONDS)); }
                            catch (InterruptedException e) { throw new IllegalStateException(e); }
                            int rows = tasks.insert(task);
                            s.setRollbackOnly();
                            return rows;
                        });
                    } catch (RuntimeException e) {
                        for (Throwable c=e; c!=null; c=c.getCause()) {
                            if (c instanceof SQLException se && se.getErrorCode()==1213) return 1213;
                        }
                        throw e;
                    }
                }));
            }
            assertTrue(ready.await(10,TimeUnit.SECONDS));
            var locks = db.queryForList("""
                SELECT engine_transaction_id,lock_mode,lock_status,lock_data FROM performance_schema.data_locks
                WHERE object_schema=DATABASE() AND object_name='order_timeout_task'
                AND index_name='uk_order_rule_deleted' AND lock_data LIKE 'supremum%'
                """);
            System.out.println("tail legacy="+legacy+" locks="+locks);
            assertEquals(legacy ? 2 : 0, locks.size());
            go.countDown();
            var results = new java.util.ArrayList<Integer>();
            for (var f : calls) results.add(f.get(15,TimeUnit.SECONDS));
            results.sort(Integer::compareTo);
            System.out.println("tail legacy="+legacy+" inserts="+results);
            assertEquals(java.util.List.of(1,legacy ? 1213 : 1),results);
        } finally { go.countDown(); pool.shutdownNow(); }
    }

    @Test void duplicateStatementDoesNotPoisonSpringTransaction() {
        long order = pending();
        long id = number("SELECT id FROM order_timeout_task WHERE order_id=?",order);
        tx.executeWithoutResult(s -> {
            var task = tasks.selectById(id);
            task.setId(null);
            task.setTaskNo(UUID.randomUUID().toString());
            var error = assertThrows(DuplicateKeyException.class, () -> tasks.insert(task));
            var sql = assertInstanceOf(SQLException.class,error.getMostSpecificCause());
            System.out.printf("duplicate errno=%d state=%s msg=%s rollbackOnly=%s%n",
                    sql.getErrorCode(),sql.getSQLState(),sql.getMessage(),s.isRollbackOnly());
            assertEquals(1062,sql.getErrorCode());
            assertEquals("23000",sql.getSQLState());
            assertTrue(sql.getMessage().endsWith("uk_order_rule_deleted'"));
            assertEquals(id,number("SELECT id FROM order_timeout_task WHERE order_id=? AND rule_code=? AND deleted=0 FOR SHARE",order,task.getRuleCode()));
            assertFalse(s.isRollbackOnly());
        });
    }
}
