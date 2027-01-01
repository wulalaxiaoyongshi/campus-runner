package com.campus.runner.testing;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.sql.SQLException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class, OrderAcceptConcurrencyIntegrationTest.Config.class})
abstract class AcceptDeadlockFixture extends IntegrationTestBase {
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaFeedbackService unusedDeliveryFeedback;
    @Autowired AutowireCapableBeanFactory beans;
    final OrderAcceptConcurrencyIntegrationTest h=new OrderAcceptConcurrencyIntegrationTest();

    void selectControl(String mode) {}
    void clearControl() {}
    private void beforeWaiterUpdate(String mode) {
        if (!mode.endsWith("-primary")) return;
        // Only the losing connection's order lookup changes. Restore before returning it to Hikari.
        String original=h.db.queryForObject("SELECT @@session.optimizer_switch", String.class);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void beforeCompletion() {
                h.db.update("SET SESSION optimizer_switch=?", original);
            }
        });
        h.db.execute("SET SESSION optimizer_switch='index_merge=off'");
    }

    private long statusEntries(String key, int status) {
        return h.number("SELECT COUNT(*) FROM idempotent_record FORCE INDEX (idx_process_status) WHERE process_status=? AND idempotent_key=? AND deleted=0", status, key);
    }

    private static void await(CountDownLatch gate) throws InterruptedException {
        assertTrue(gate.await(12,TimeUnit.SECONDS),"coordination timed out");
    }
    private static SQLException mysqlError(Throwable e) {
        for(Throwable cause=e;cause!=null;cause=cause.getCause()) {
            if(cause instanceof SQLException sql && sql.getErrorCode()==1213) return sql;
        }
        return null;
    }

    void compete(String mode) throws Exception {
        beans.autowireBean(h);
        var f=h.paid(2);
        var loser=f.runners().get(0);
        var winner=f.runners().get(1);
        var inserted=new CountDownLatch(1);
        var atSnapshot=new CountDownLatch(1);
        var allowSnapshot=new CountDownLatch(1);
        var waiter=new AtomicLong();
        var holder=new AtomicLong();
        var workers=Executors.newFixedThreadPool(2);
        try {
            var losing=workers.submit(()->h.probe.during((sql,stmt,rows)->{
                if(rows==null && sql.startsWith("update campus_order")) {
                    beforeWaiterUpdate(mode);
                    waiter.set(h.number("SELECT CONNECTION_ID()"));
                    System.out.printf("DL_WAITER mode=%s key=%s sql=%s%n",mode,loser.key(f.order()),stmt);
                    inserted.countDown();
                    await(atSnapshot);
                }
            },()->h.accept(f,loser)));
            await(inserted);
            Future<RunnerOrderActionVO> winning=workers.submit(()->{
                selectControl(mode);
                try {
                    return h.probe.during((sql,stmt,rows)->{
                        if(rows==null && sql.startsWith("update idempotent_record")) {
                            holder.set(h.number("SELECT CONNECTION_ID()"));
                            String rendered = stmt.toString();
                            String prefix = "com.mysql.cj.jdbc.ClientPreparedStatement: ";
                            assertTrue(rendered.contains(prefix), "Missing Connector/J bound SQL");
                            String bound = rendered.substring(rendered.indexOf(prefix) + prefix.length());
                            var explain = h.db.queryForMap("EXPLAIN " + bound);
                            System.out.printf("DL_SNAPSHOT mode=%s key=%s plan=%s sql=%s%n",mode,winner.key(f.order()),explain,bound);
                            if (mode.startsWith("production")) {
                                assertEquals("uk_idempotent_key", explain.get("key"));
                                assertNotEquals("index_merge", explain.get("type"));
                                assertEquals(1, statusEntries(winner.key(f.order()), 0));
                            }
                            atSnapshot.countDown();
                            await(allowSnapshot);
                        }
                    },()->h.accept(f,winner));
                } finally {clearControl();}
            });
            await(atSnapshot);
            long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(6);
            boolean seen=false;
            while(System.nanoTime()<end) {
                var edges=h.db.queryForList("""
                    SELECT a.processlist_id waiter,b.processlist_id holder,w.requesting_engine_transaction_id waiterTrx,
                    w.blocking_engine_transaction_id holderTrx,l.lock_mode,l.lock_data,l.index_name
                    FROM performance_schema.data_lock_waits w JOIN performance_schema.data_locks l
                    ON l.engine_lock_id=w.requesting_engine_lock_id JOIN performance_schema.threads a ON a.thread_id=w.requesting_thread_id
                    JOIN performance_schema.threads b ON b.thread_id=w.blocking_thread_id
                    WHERE a.processlist_id=? AND b.processlist_id=? AND l.object_schema=DATABASE() AND l.object_name='campus_order'
                    """,waiter.get(),holder.get());
                if(!edges.isEmpty()) {
                    seen=true;
                    System.out.println("DL_EDGE "+mode+" "+edges);
                    if (mode.endsWith("-primary")) assertEquals("PRIMARY", edges.getFirst().get("index_name"));
                    break;
                }
                Thread.sleep(10);
            }
            if(!seen) {
                System.out.printf("DL_MISSING waiter=%d holder=%d waiting=%s locks=%s%n",waiter.get(),holder.get(),
                    h.db.queryForList("SELECT * FROM performance_schema.data_lock_waits"),
                    h.db.queryForList("SELECT engine_transaction_id,object_name,index_name,lock_mode,lock_data FROM performance_schema.data_locks WHERE lock_status='WAITING'"));
                if(losing.isDone()) losing.get();
            }
            assertTrue(seen,"missing database wait between designated worker transactions");
            allowSnapshot.countDown();
            var result=winning.get(15,TimeUnit.SECONDS);
            Throwable failure=assertThrows(ExecutionException.class,()->losing.get(15,TimeUnit.SECONDS)).getCause();
            SQLException dead=mysqlError(failure);
            if(mode.startsWith("idx_process_status")) assertNotNull(dead);
            if(mode.equals("uk_idempotent_key") || mode.startsWith("production")) assertNull(dead);
            if(dead==null) {
                assertInstanceOf(BusinessException.class,failure);
                assertEquals("订单已被接走或状态已发生变化",failure.getMessage());
            }
            assertEquals(0,h.number("SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=?",loser.key(f.order())));
            h.verify(f,winner,result,1);
            assertEquals(0, statusEntries(winner.key(f.order()), 0));
            assertEquals(1, statusEntries(winner.key(f.order()), 1));
            System.out.printf("DL_RESULT mode=%s order=%d code=%d sqlState=%s loserKeys=0 winnerKeys=1%n",
                    mode,f.order(),dead==null?0:dead.getErrorCode(),dead==null?"businessConflict":dead.getSQLState());
        } finally {
            atSnapshot.countDown();allowSnapshot.countDown();workers.shutdownNow();
            assertTrue(workers.awaitTermination(20,TimeUnit.SECONDS));
        }
    }
}
