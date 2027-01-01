package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;
import java.util.concurrent.*;
import static java.util.concurrent.TimeUnit.*;
import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class,PaymentTimeoutRaceIntegrationTest.Config.class,
        OutboxReliabilityIntegrationTest.Config.class})
class OutboxPoolOccupancyIntegrationTest extends IntegrationTestBase {
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaCacheService etaCache;
    @Autowired HikariDataSource pool;
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired OutboxSendRecorder sender;
    private final PaymentTimeoutRaceIntegrationTest h=new PaymentTimeoutRaceIntegrationTest();

    private static class Sample {
        final long event;
        final String key;
        long connection, entered, released, beforeCommit, completed;
        int completionStatus=-1;
        Sample(long event,String key) {this.event=event;this.key=key;}
    }
    private static void await(CountDownLatch gate) {
        try { assertTrue(gate.await(10,SECONDS),"synchronization deadline"); }
        catch(InterruptedException ex) {Thread.currentThread().interrupt();throw new AssertionError(ex);}
    }
    private void publish(Sample sample,int delay,boolean timeout,CountDownLatch ready,CountDownLatch start) {
        sender.during(new OutboxSendRecorder.Boundary() {
            @Override public void entering() {
                sample.entered=System.nanoTime();
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                sample.connection=h.db.queryForObject("SELECT CONNECTION_ID()",Long.class);
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                    @Override public void beforeCommit(boolean readOnly) { sample.beforeCommit=System.nanoTime(); }
                    @Override public void afterCompletion(int status) {
                        sample.completed=System.nanoTime();
                        sample.completionStatus=status;
                    }
                });
                ready.countDown();
                await(start);
                sample.released=System.nanoTime();
                try {if(delay>0) MILLISECONDS.sleep(delay);}
                catch(InterruptedException ex) {Thread.currentThread().interrupt();throw new AssertionError(ex);}
                if(timeout) throw new IllegalStateException("controlled MQ timeout");
            }
        },() -> h.publisher.publishOne(sample.event));
    }
    private void verifyLocks(Connection observer,List<Sample> samples,String mode) throws Exception {
        try(var query=observer.prepareStatement("""
            SELECT l.lock_mode,l.lock_data FROM performance_schema.data_locks l
            JOIN performance_schema.threads t ON t.thread_id=l.thread_id
            WHERE t.processlist_id=? AND l.object_schema=DATABASE() AND l.object_name='outbox_event'
            AND l.index_name='PRIMARY' AND l.lock_type='RECORD' AND l.lock_status='GRANTED'
            """)) {
            query.setQueryTimeout(4);
            for(var sample:samples) {
                query.setLong(1,sample.connection);
                boolean found=false;
                try(var rows=query.executeQuery()) {
                    while(rows.next()) {
                        String lock=rows.getString(1);
                        if(lock.startsWith("X") && Long.toString(sample.event).equals(rows.getString(2))) {
                            System.out.printf("POOL_LOCK mode=%s event=%d connection=%d modeHeld=%s%n",
                                    mode,sample.event,sample.connection,lock);
                            found=true;
                        }
                    }
                }
                assertTrue(found,"missing granted primary-key lock for event "+sample.event);
            }
        }
    }
    @ParameterizedTest @ValueSource(strings={"immediate","100ms","500ms","2s","timeout"})
    void poolOccupation(String mode) throws Exception {
        beans.autowireBean(h);
        assertEquals(4,pool.getMaximumPoolSize());
        int delay=switch(mode) {case "immediate"->0;case "100ms"->100;case "500ms"->500;case "2s"->2000;case "timeout"->3000;default->throw new IllegalArgumentException(mode);};
        boolean timeout=mode.equals("timeout");
        var samples=new ArrayList<Sample>();
        long order=0;
        for(int i=0;i<4;i++) {
            var f=h.pending();
            samples.add(new Sample(h.event(f),f.keys()));
            order=f.order();
        }
        final long queryOrder=order;
        var group=Executors.newFixedThreadPool(5);
        var ready=new CountDownLatch(5);
        var start=new CountDownLatch(1);
        var mx=pool.getHikariPoolMXBean();
        try(var observer=DriverManager.getConnection(pool.getJdbcUrl(),pool.getUsername(),System.getenv("TX_TEST_MYSQL_PASSWORD"))) {
            TestDatabaseIdentity.verify(observer,TestDatabaseIdentity.expectedUuid());
            observer.setReadOnly(true);
            var publishers=samples.stream().map(s -> group.submit(() -> publish(s,delay,timeout,ready,start))).toList();
            var query=group.submit(() -> {
                ready.countDown();await(start);
                long begin=System.nanoTime();
                assertEquals(0,h.db.queryForObject("SELECT order_status FROM campus_order WHERE id=?",Integer.class,queryOrder));
                return NANOSECONDS.toMicros(System.nanoTime()-begin);
            });
            await(ready);
            verifyLocks(observer,samples,mode);
            int active=mx.getActiveConnections(),idle=mx.getIdleConnections(),maxWaiting=0;
            assertEquals(4,active);assertEquals(0,idle);
            start.countDown();
            long deadline=System.nanoTime()+SECONDS.toNanos(12);
            while(!query.isDone() && System.nanoTime()<deadline) {
                maxWaiting=Math.max(maxWaiting,mx.getThreadsAwaitingConnection());
                MILLISECONDS.sleep(1);
            }
            long queryUs=query.get(2,SECONDS);
            for(var job:publishers) job.get(10,SECONDS);
            if(delay>=100) assertTrue(maxWaiting>=1,"ordinary query never observed waiting for a connection");
            for(var s:samples) {
                assertEquals(TransactionSynchronization.STATUS_COMMITTED,s.completionStatus);
                assertEquals(timeout?2:1,h.eventStatus(s.event));
                assertEquals(timeout?0:1,sender.receipts(s.key));
                long held=NANOSECONDS.toMicros(s.beforeCommit-s.entered);
                assertTrue(held>=delay*1000L);
                System.out.printf("POOL_TX mode=%s event=%d connection=%d setupUs=%d heldLowerBoundUs=%d untilCompletionUs=%d state=%d%n",
                        mode,s.event,s.connection,NANOSECONDS.toMicros(s.released-s.entered),held,
                        NANOSECONDS.toMicros(s.completed-s.entered),h.eventStatus(s.event));
            }
            if(!timeout) {
                var keys=new HashSet<String>();
                for(int i=0;i<4;i++) keys.add(sender.deliveries.remove().getKeys());
                assertEquals(new HashSet<>(samples.stream().map(s -> s.key).toList()),keys);
            }
            assertEquals(0,mx.getActiveConnections());assertEquals(0,mx.getThreadsAwaitingConnection());
            System.out.printf("POOL_RESULT mode=%s delayMs=%d peakActive=%d minIdle=%d maxWaiting=%d order=%d queryUs=%d activeAfter=%d idleAfter=%d%n",
                    mode,delay,active,idle,maxWaiting,queryOrder,queryUs,mx.getActiveConnections(),mx.getIdleConnections());
        } finally {
            start.countDown();
            group.shutdownNow();
            assertTrue(group.awaitTermination(12,SECONDS));
        }
    }
}
