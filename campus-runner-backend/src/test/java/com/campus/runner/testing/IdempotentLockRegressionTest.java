package com.campus.runner.testing;

import com.campus.runner.modules.idempotent.mapper.IdempotentRecordMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class IdempotentLockRegressionTest extends IntegrationTestBase {
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired IdempotentRecordMapper mapper;
    private static final String READ = "SELECT response_body FROM idempotent_record WHERE idempotent_key=? AND deleted=0";
    private static final String RESPONSE = "{\"result\":\"committed\"}";

    private void commitRecord(String key) {
        tx.executeWithoutResult(s -> {
            assertEquals(1, mapper.tryInsert(key,1,null,null,"fixed",null,0L));
            assertEquals(1, mapper.markSuccess(key,RESPONSE,0L));
        });
    }

    @Test void fix01ExclusiveUpgrade() throws Exception { compareReaders(false); }
    @Test void fix02SharedCurrentRead() throws Exception { compareReaders(true); }

    // A rolled-back insert reserves a free PK. A committed successor separates it
    // from the tail gap, so the barrier isolates the business-key S -> X conversion.
    private long reservePrimarySlot() {
        long id=tx.execute(status->{
            assertEquals(1,mapper.tryInsert("slot:"+UUID.randomUUID(),1,null,null,"fixed",null,0L));
            long allocated=db.queryForObject("SELECT LAST_INSERT_ID()",Long.class);
            status.setRollbackOnly();
            return allocated;
        });
        commitRecord("guard:"+UUID.randomUUID());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE id=?",Integer.class,id));
        return id;
    }

    private void compareReaders(boolean shared) throws Exception {
        String key="fix:"+UUID.randomUUID();
        commitRecord(key);
        var barrier=new CyclicBarrier(2);
        var workers=Executors.newFixedThreadPool(2,Thread.ofPlatform().name("lock-control-",0).factory());
        var observer=Executors.newSingleThreadScheduledExecutor();
        boolean natural=Boolean.getBoolean("locks.naturalPrimary");
        long[] slots=natural?new long[2]:new long[]{reservePrimarySlot(),reservePrimarySlot()};
        java.util.function.IntFunction<String> reader=index -> tx.execute(s -> {
            int inserted=natural?mapper.tryInsert(key,1,null,null,"fixed",null,0L):
                    db.update("INSERT IGNORE INTO idempotent_record(id,idempotent_key,biz_type,request_hash) VALUES (?,?,1,'fixed')",slots[index],key);
            assertEquals(0,inserted);
            synchronize(barrier);
            if (shared) {
                String result=mapper.selectByKeyForShare(key).getResponseBody();
                synchronize(barrier); // Both readers still hold their locks.
                return result;
            }
            return db.queryForObject(READ+" FOR UPDATE",String.class,key);
        });
        int victims=0;
        try {
            var futures=List.of(workers.submit(()->reader.apply(0)),workers.submit(()->reader.apply(1)));
            observer.schedule(()->inspectWait(key),1,TimeUnit.SECONDS);
            for(var future:futures) {
                try { assertEquals(RESPONSE,future.get(20,TimeUnit.SECONDS)); }
                catch(ExecutionException ex) {
                    if (!"deadlock".equals(OrderIdempotencyIntegrationTest.classify(ex.getCause()))) throw ex;
                    victims++;
                }
            }
            assertEquals(shared?0:1,victims);
            System.out.printf("lockControl key=%s shared=%s readers=2 committedReads=%d mysql1213=%d%n",key,shared,2-victims,victims);
        } finally {
            observer.shutdownNow();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(20,TimeUnit.SECONDS));
        }
    }
    private void inspectWait(String key) {
        System.out.println("wait diagnostic "+key+" "+db.queryForList("""
            SELECT w.requesting_engine_transaction_id waiter,w.blocking_engine_transaction_id blocker,
                   r.index_name,r.lock_type,r.lock_mode requested,b.lock_mode held,r.lock_data
            FROM performance_schema.data_lock_waits w
            JOIN performance_schema.data_locks r ON r.engine=w.engine AND r.engine_lock_id=w.requesting_engine_lock_id
            JOIN performance_schema.data_locks b ON b.engine=w.engine AND b.engine_lock_id=w.blocking_engine_lock_id
            WHERE r.object_schema=DATABASE() AND r.object_name='idempotent_record'
            """));
        Thread.getAllStackTraces().forEach((thread,stack)->{
            if(thread.getName().startsWith("lock-control-")) System.out.println(thread.getName()+" "+java.util.Arrays.toString(stack));
        });
    }
    private static void synchronize(CyclicBarrier barrier) {
        try { barrier.await(8,TimeUnit.SECONDS); }
        catch(InterruptedException ex) { Thread.currentThread().interrupt(); throw new IllegalStateException(ex); }
        catch(BrokenBarrierException|TimeoutException ex) { throw new IllegalStateException(ex); }
    }
    @Test void fix03SnapshotAndCurrentReads() throws Exception {
        String key="view:"+UUID.randomUUID();
        var writer=Executors.newSingleThreadExecutor();
        try {
            tx.executeWithoutResult(s -> {
                assertEquals("REPEATABLE-READ",db.queryForObject("SELECT @@SESSION.transaction_isolation",String.class));
                assertTrue(db.queryForList(READ,key).isEmpty());
                var committed=writer.submit(() -> commitRecord(key));
                try { committed.get(10,TimeUnit.SECONDS); }
                catch(InterruptedException ex) {Thread.currentThread().interrupt(); throw new IllegalStateException(ex);}
                catch(ExecutionException|TimeoutException ex) {throw new IllegalStateException(ex);}
                assertTrue(db.queryForList(READ,key).isEmpty());
                assertEquals(RESPONSE,mapper.selectByKeyForShare(key).getResponseBody());
                assertEquals(RESPONSE,db.queryForObject(READ+" FOR UPDATE",String.class,key));
                System.out.printf("snapshot key=%s afterWriterCommit plain=0 share=1 update=1%n",key);
            });
        } finally {
            writer.shutdownNow();
            assertTrue(writer.awaitTermination(20,TimeUnit.SECONDS));
        }
    }
}
