package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.timeout.mq.OrderTimeoutRocketMqConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import java.util.function.Supplier;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import com.campus.runner.testing.PaymentTimeoutRaceIntegrationTest.Fixture;
import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class, PaymentTimeoutRaceIntegrationTest.Config.class, OutboxReliabilityIntegrationTest.Config.class})
class OutboxReliabilityIntegrationTest extends IntegrationTestBase {
    @org.springframework.boot.test.context.TestConfiguration
    static class Config {
        @org.springframework.context.annotation.Bean
        @org.springframework.context.annotation.Primary
        OutboxSendRecorder recorder() { return new OutboxSendRecorder(); }
    }
    @Autowired OutboxSendRecorder sender;
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaCacheService etaCache;
    @Autowired AutowireCapableBeanFactory beans;
    private final PaymentTimeoutRaceIntegrationTest h = new PaymentTimeoutRaceIntegrationTest();
    private final OrderIdempotencyIntegrationTest creation = new OrderIdempotencyIntegrationTest();
    private OrderTimeoutRocketMqConsumer listener;

    @BeforeEach void wireFixtures() {
        beans.autowireBean(h);
        beans.autowireBean(creation);
        listener = new OrderTimeoutRocketMqConsumer(h.consumer);
    }

    @Test void ob01() throws Exception {
        var f = h.pending();
        var replay = f.owner().pendingOrder(h.orders);
        assertEquals(f.order(), replay.getOrderId());
        creation.committed(f.owner(), replay);
        assertEquals(1, creation.number("""
            SELECT COUNT(*) FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id
            WHERE t.id=? AND e.aggregate_id=t.id AND e.aggregate_type='ORDER_TIMEOUT_TASK'
              AND e.event_type='ORDER_TIMEOUT_CREATED' AND e.event_key=CONCAT('ORDER_TIMEOUT_TASK:',t.id)
              AND e.mq_keys=CONCAT(e.event_key,':ORDER:',t.order_id)
              AND e.event_payload->>'$.taskId'=t.id AND e.event_payload->>'$.orderId'=t.order_id
              AND e.scheduled_time=t.timeout_time AND e.event_status=0 AND e.retry_count=0
              AND e.published_time IS NULL AND e.rocketmq_message_id IS NULL
            """, f.task()));
        creation.rollBack(creation.fixture());
    }

    private static final String FAILURE = "OB simulated send timeout";
    private static final OutboxSendRecorder.Boundary NO_RECEIPT = new OutboxSendRecorder.Boundary() {
        @Override public void entering() { throw new IllegalStateException(FAILURE); }
    };
    static Stream<Arguments> matrix() {
        return Stream.of("normal","recover","dead","contend","commit","duplicate","payment").flatMap(mode -> {
            int count = switch (mode) { case "normal" -> 30; case "dead" -> 20; default -> 50; };
            return IntStream.rangeClosed(1, Boolean.getBoolean("outbox.formal") ? count : 1)
                    .mapToObj(i -> Arguments.of(mode, i));
        });
    }

    private void scan(long event) {
        long start = System.nanoTime();
        int[] handled = new int[1];
        h.sqlProbe.scan(event, () -> handled[0] = h.publisher.publishDueEvents(10));
        System.out.printf("OB_SCAN event=%d handled=%d elapsedUs=%d state=%s%n", event, handled[0],
                (System.nanoTime()-start)/1000, h.db.queryForMap("""
                SELECT event_status,retry_count,next_retry_time,fail_reason,published_time,rocketmq_message_id,version
                FROM outbox_event WHERE id=?
                """,event));
    }
    private void eligible(long id) {
        assertEquals(1,h.db.update("UPDATE outbox_event SET next_retry_time=NOW(3)-INTERVAL 1 SECOND WHERE id=? AND event_status=2",id));
    }
    private void fail(Fixture f) { sender.during(NO_RECEIPT, () -> scan(h.event(f))); }

    private void assertFailed(Fixture f, int tries, boolean dead, String reason) {
        assertEquals(1, creation.number("""
                SELECT COUNT(*) FROM outbox_event e JOIN order_timeout_task t ON t.outbox_event_id=e.id
                JOIN campus_order o ON o.id=t.order_id WHERE t.id=? AND t.task_status=0 AND t.retry_count=0
                AND o.order_status=0 AND e.event_status=? AND e.retry_count=? AND e.fail_reason LIKE ?
                AND e.published_time IS NULL AND e.rocketmq_message_id IS NULL
                AND ((e.event_status=3 AND e.next_retry_time IS NULL) OR
                     (e.event_status=2 AND TIMESTAMPDIFF(MICROSECOND,e.update_time,e.next_retry_time)=?))
                """, f.task(),dead?3:2,tries,"%"+reason+"%",h.properties.getPublishRetryIntervalSeconds()*1_000_000L));
    }

    private MessageExt received(Fixture f) {
        var message = sender.deliveries.remove();
        assertEquals(f.keys(),message.getKeys());
        assertEquals(1,h.eventStatus(h.event(f)));
        return message;
    }

    private void rejectFirst(Fixture f) {
        fail(f);
        assertFailed(f,1,false,FAILURE);
        assertEquals(1,sender.attempts(f.keys()));
        assertEquals(0,sender.receipts(f.keys()));
        scan(h.event(f));
        assertEquals(1,sender.attempts(f.keys()));
    }

    @Test void ob02AndOb03() throws Exception {
        var f=h.pending();
        compete(f,2,true);
        assertFailed(f,1,false,FAILURE);
        scan(h.event(f));
        assertEquals(1,sender.attempts(f.keys()));
        assertEquals(0,sender.receipts(f.keys()));
    }

    private static void await(CountDownLatch gate) {
        try { assertTrue(gate.await(12,TimeUnit.SECONDS),"gate timed out"); }
        catch (InterruptedException ex) { Thread.currentThread().interrupt(); throw new AssertionError(ex); }
    }

    private void compete(Fixture f,int workers,boolean failFirst) throws Exception {
        long id=h.event(f);
        var entered=new CountDownLatch(1);
        var release=new CountDownLatch(1);
        var connection=new AtomicLong();
        var pool=Executors.newFixedThreadPool(workers);
        try {
            var first=pool.submit(() -> sender.during(new OutboxSendRecorder.Boundary() {
                @Override public void entering() {
                    assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                    connection.set(creation.number("SELECT CONNECTION_ID()"));
                    entered.countDown();
                    await(release);
                    if(failFirst) throw new IllegalStateException(FAILURE);
                }
            }, () -> scan(id)));
            await(entered);
            var second=pool.submit(() -> scan(id));
            observeWait(id,connection.get());
            var others=IntStream.range(2,workers).mapToObj(i -> pool.submit(() -> scan(id))).toList();
            release.countDown();
            first.get(20,TimeUnit.SECONDS);
            second.get(20,TimeUnit.SECONDS);
            for(var worker:others) worker.get(20,TimeUnit.SECONDS);
        } finally {
            release.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));
        }
        assertEquals(1,sender.attempts(f.keys()));
    }

    private void observeWait(long id,long blocker) throws Exception {
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        boolean observed=false;
        while(System.nanoTime()<end) {
            var edges=h.db.queryForList("""
                SELECT b.processlist_id blocker,q.processlist_id waiter,l.lock_mode,l.lock_data
                FROM performance_schema.data_lock_waits w
                JOIN performance_schema.threads b ON b.thread_id=w.blocking_thread_id
                JOIN performance_schema.threads q ON q.thread_id=w.requesting_thread_id
                JOIN performance_schema.data_locks l ON l.engine_lock_id=w.requesting_engine_lock_id
                WHERE b.processlist_id=? AND l.object_schema=DATABASE() AND l.object_name='outbox_event'
                  AND l.index_name='PRIMARY' AND l.lock_status='WAITING'
                """,blocker);
            if(!edges.isEmpty()) {
                System.out.printf("OB_LOCK event=%d observed=%s%n",id,edges);
                observed=true;
                break;
            }
            Thread.sleep(10);
        }
        assertTrue(observed,"no matching Outbox lock wait");
    }

    @Test void nonOkSendStatusDiagnostic() throws Exception {
        var f=h.pending();
        long id=h.event(f);
        sender.during(new OutboxSendRecorder.Boundary() {
            @Override public String sendStatus() {return "FLUSH_DISK_TIMEOUT";}
        },() -> scan(id));
        var uncertain=sender.deliveries.remove();
        assertEquals(f.keys(),uncertain.getKeys());
        assertFailed(f,1,false,"FLUSH_DISK_TIMEOUT");
        eligible(id);
        scan(id);
        assertEquals(1,h.eventStatus(id),"confirmed retry publishes the event");
        var message=received(f);
        assertNotEquals(uncertain.getMsgId(),message.getMsgId());
        System.out.printf("OB_DIAGNOSTIC event=%d initialStatus=2 recoveredStatus=1 id=%s%n",id,message.getMsgId());
    }

    @Test void earlyConsumerWaitsForInFlightPublisher() throws Exception {
        var f=h.pending();
        long id=h.event(f);
        var arrived=new CountDownLatch(1);
        var release=new CountDownLatch(1);
        var blocker=new AtomicLong();
        var pool=Executors.newFixedThreadPool(2);
        try {
            var publish=pool.submit(() -> sender.during(new OutboxSendRecorder.Boundary(){
                @Override public void received(){
                    blocker.set(creation.number("SELECT CONNECTION_ID()"));
                    arrived.countDown();await(release);
                }
            },() -> scan(id)));
            await(arrived);
            var original=sender.deliveries.remove();
            var consume=pool.submit(() -> listener.onMessage(original));
            observeWait(id,blocker.get());
            release.countDown();
            publish.get(20,TimeUnit.SECONDS);
            consume.get(20,TimeUnit.SECONDS);
            assertEquals(1,creation.number("""
                SELECT COUNT(*) FROM outbox_event e JOIN order_timeout_task t ON t.outbox_event_id=e.id
                WHERE e.id=? AND e.event_status=0 AND e.next_retry_time>=t.timeout_time
                AND e.scheduled_time=t.timeout_time AND e.rocketmq_message_id=? AND t.task_status=0
                """,id,original.getMsgId()));
            scan(id);
            assertEquals(1,sender.attempts(f.keys()));
            h.advance(f);scan(id);listener.onMessage(received(f));
            h.terminal(f,h.state(h.db,f,"earlyAfterPublisherCommit"),false,1);
        } finally {
            release.countDown();pool.shutdownNow();
            assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));
        }
    }

    private void beforeCommitFailure(Fixture f) {
        long id=h.event(f);
        var observed=new AtomicBoolean();
        var rolledBack=new AtomicBoolean();
        h.probe.during((sql,statement,rows) -> {
            if(rows==null || !sql.startsWith("update outbox_event")) return;
            assertEquals(1,rows);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void beforeCommit(boolean readOnly) {
                    assertEquals(1,h.eventStatus(id));
                    assertEquals(1,sender.receipts(f.keys()));
                    observed.set(true);
                    System.out.printf("OB_BEFORE_COMMIT event=%d connection=%d mapperRows=1 state=1%n",
                            id,creation.number("SELECT CONNECTION_ID()"));
                    throw new IllegalStateException("OB07 injected before JDBC commit");
                }
                @Override public void afterCompletion(int status) { rolledBack.set(status==STATUS_ROLLED_BACK); }
            });
        }, () -> {scan(id); return null;});
        assertTrue(observed.get());
        assertTrue(rolledBack.get());
        assertEquals(1,creation.number("""
            SELECT COUNT(*) FROM outbox_event WHERE id=? AND event_status=0 AND version=0
            AND retry_count=0 AND published_time IS NULL AND rocketmq_message_id IS NULL
            """,id));
        System.out.printf("OB_ROLLBACK event=%d receiptCount=%d committedState=0 version=0%n",id,sender.receipts(f.keys()));
    }

    private List<MessageExt> doubleDelivery(Fixture f) {
        beforeCommitFailure(f);
        scan(h.event(f));
        var first=received(f);
        var second=received(f);
        assertNotEquals(first.getMsgId(),second.getMsgId());
        assertEquals(second.getMsgId(),h.db.queryForObject("SELECT rocketmq_message_id FROM outbox_event WHERE id=?",String.class,h.event(f)));
        return List.of(first,second);
    }

    private void parallel(Runnable left,Runnable right) throws Exception {
        var pool=Executors.newFixedThreadPool(2);
        var ready=new CountDownLatch(2);
        try {
            var jobs=Stream.of(left,right).map(action -> pool.submit(() -> {
                ready.countDown();await(ready);action.run();
            })).toList();
            for(var job:jobs) job.get(25,TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));
        }
    }

    @Test void ob06DifferentEventsAndFiveScanners() throws Exception {
        var a=h.pending();
        compete(a,5,false);
        received(a);
        var b=h.pending();
        var c=h.pending();
        var both=new CountDownLatch(2);
        var barrier=new OutboxSendRecorder.Boundary() {
            @Override public void entering() {both.countDown();await(both);}
        };
        parallel(() -> sender.during(barrier,() -> scan(h.event(b))),() -> sender.during(barrier,() -> scan(h.event(c))));
        assertEquals(2,sender.deliveries.size());
        var keys=java.util.Set.of(sender.deliveries.remove().getKeys(),sender.deliveries.remove().getKeys());
        assertEquals(java.util.Set.of(b.keys(),c.keys()),keys);
        assertEquals(1,h.eventStatus(h.event(b)));
        assertEquals(1,h.eventStatus(h.event(c)));
    }

    @Test void ob07UncertainSendAndMapperFailure() throws Exception {
        for(boolean lostReply: List.of(true,false)) {
            var f=h.pending();
            h.due(f);
            long id=h.event(f);
            if(lostReply) {
                sender.during(new OutboxSendRecorder.Boundary() {
                    @Override public void received() {throw new IllegalStateException("lost reply");}
                },() -> scan(id));
            } else {
                var once=new AtomicBoolean(true);
                h.probe.during((sql,s,rows) -> {
                    if(rows==null && sql.startsWith("update outbox_event") && once.getAndSet(false))
                        throw new IllegalStateException("mapper unavailable");
                },() -> {scan(id);return null;});
                assertFalse(once.get());
            }
            assertEquals(1,sender.receipts(f.keys()));
            assertFailed(f,1,false,lostReply?"lost reply":"mapper unavailable");
            eligible(id);scan(id);
            listener.onMessage(received(f));
            listener.onMessage(received(f));
            h.terminal(f,h.state(h.db,f,"uncertain"),false,1);
        }
    }

    private void exhaust(Fixture f) throws Exception {
        long id=h.event(f);
        int max=Math.toIntExact(creation.number("SELECT max_retry_count FROM outbox_event WHERE id=?",id));
        assertTrue(max>0);
        for(int i=1;i<=max;i++) {
            if(i>1) eligible(id);
            fail(f);
            assertFailed(f,i,i==max,FAILURE);
        }
        scan(id);
        assertEquals(max,sender.attempts(f.keys()));
        assertEquals(0,sender.receipts(f.keys()));
        var row=h.state(h.db,f,"dead");
        PaymentTimeoutRaceIntegrationTest.columns(row,0,"alerts","close_logs","payments","funds","consumptions","task_status");
    }

    @Test void ob05AdminRecovery() throws Exception {
        var f=h.pending();
        exhaust(f);
        recoverDeadTask(f);
    }

    void recoverDeadTask(Fixture f) {
        long dead=h.event(f);
        var when=LocalDateTime.of(2000,1,1,0,0).plusSeconds(f.task());
        h.db.update("UPDATE order_timeout_task SET timeout_time=?,next_retry_time=? WHERE id=?",when,when,f.task());
        assertEquals(1,creation.number("SELECT COUNT(*) FROM order_timeout_task WHERE timeout_time=?",when));
        var req=new com.campus.runner.modules.timeout.dto.TimeoutCompensationScanRequest();
        req.setBeginTime(when);req.setEndTime(when);req.setRequestId(h.uuid());
        var hash=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(h.uuid());
        long admin=h.tx.execute(s -> OrderFixture.insert(h.db,
                "INSERT INTO admin_user(username,password,real_name,super_admin_flag) VALUES (?,?,'OB05',0)",h.uuid(),hash));
        cn.dev33.satoken.context.mock.SaTokenContextMockUtil.setMockContext(() -> {
            com.campus.runner.common.auth.StpKit.ADMIN.login(admin);
            assertEquals(3,h.adminTimeout.getTaskDetail(f.task()).getOutboxEvent().getEventStatus());
            assertEquals(1,h.adminTimeout.compensationScan(req).getRepublishedCount());
            long replacement=h.event(f);
            assertNotEquals(dead,replacement);
            assertEquals(1,h.adminTimeout.compensationScan(req).getRepublishedCount());
            assertEquals(replacement,h.event(f));
            scan(replacement);
            var delivery=sender.deliveries.remove();
            assertTrue(delivery.getKeys().contains(req.getRequestId()));
            listener.onMessage(delivery);
            req.setRequestId(h.uuid());
            assertEquals(0,h.adminTimeout.compensationScan(req).getScannedCount());
            return true;
        });
        assertEquals(3,h.eventStatus(dead));
        assertEquals(1,creation.number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=11",f.order()));
    }

    @Test void ob08FailureThenSameKey() throws Exception {
        var f=h.pending();
        h.due(f);scan(h.event(f));
        var message=received(f);
        h.probe.during((sql,s,rows) -> {
            if(rows==null && sql.startsWith("update mq_consume_record") && sql.contains("consume_status = 1"))
                throw new IllegalStateException("OB08 rollback");
        },() -> {listener.onMessage(message);return null;});
        var failed=h.state(h.db,f,"failedConsumer");
        PaymentTimeoutRaceIntegrationTest.columns(failed,0,"close_logs","order_status","version");
        PaymentTimeoutRaceIntegrationTest.columns(failed,1,"failed_consumptions","retry_count");
        listener.onMessage(message);
        h.terminal(f,h.state(h.db,f,"sameKeyRetry"),false,1);
    }

    private void payAndDeliver(Fixture f,MessageExt message,String mode) throws Exception {
        var pay=new java.util.concurrent.atomic.AtomicReference<PaymentTimeoutRaceIntegrationTest.Payment>();
        Runnable submit=() -> pay.set(h.attempt(f));
        Runnable deliver=() -> listener.onMessage(message);
        switch(mode) {
            case "paidFirst" -> {submit.run();deliver.run();assertNotNull(pay.get().value());}
            case "closedFirst" -> {deliver.run();submit.run();assertNull(pay.get().value());}
            case "race" -> parallel(submit,deliver);
            default -> throw new IllegalArgumentException(mode);
        }
        listener.onMessage(message);
        h.terminal(f,h.state(h.db,f,mode),pay.get().value()!=null,1);
    }

    @Test void ob09OrderedRecovery() throws Exception {
        for(String mode:List.of("paidFirst","closedFirst")) {
            var f=h.pending();
            h.due(f);rejectFirst(f);eligible(h.event(f));scan(h.event(f));
            payAndDeliver(f,received(f),mode);
        }
    }

    @ParameterizedTest(name="{0} round {1}") @MethodSource("matrix")
    void faultMatrix(String mode,int round) throws Exception {
        var f=h.pending();
        long id=h.event(f);
        h.due(f);
        long start=System.nanoTime();
        int keys=1;
        switch(mode) {
            case "normal" -> {scan(id);listener.onMessage(received(f));}
            case "recover","payment" -> {
                rejectFirst(f);eligible(id);scan(id);
                var msg=received(f);
                if(mode.equals("payment")) payAndDeliver(f,msg,"race"); else listener.onMessage(msg);
            }
            case "dead" -> exhaust(f);
            case "contend" -> {compete(f,2,false);listener.onMessage(received(f));}
            case "commit","duplicate" -> {
                var copies=doubleDelivery(f);
                if(mode.equals("duplicate")) {
                    parallel(() -> listener.onMessage(copies.get(0)),() -> listener.onMessage(copies.get(1)));
                    listener.onMessage(copies.get(0));
                    listener.onMessage(f.message(h.uuid(),f.keys()+":alternate"));
                    keys=2;
                } else {for(var msg:copies) listener.onMessage(msg);}
            }
            default -> throw new IllegalArgumentException(mode);
        }
        long elapsed=(System.nanoTime()-start)/1000;
        var state=h.state(h.db,f,mode);
        if(!mode.equals("dead")) {
            h.terminal(f,state,PaymentTimeoutRaceIntegrationTest.n(state,"order_status")==1,keys);
            assertEquals(1,h.eventStatus(id));
            assertEquals(f.initialTaskVersion()+2,PaymentTimeoutRaceIntegrationTest.n(state,"task_version"));
            if(!mode.equals("payment")) assertEquals(10,PaymentTimeoutRaceIntegrationTest.n(state,"order_status"));
        }
        System.out.printf("OB_ROUND mode=%s round=%d order=%d task=%d event=%d attempts=%d receipts=%d status=%d elapsedUs=%d%n",
                mode,round,f.order(),f.task(),id,sender.attempts(f.keys()),sender.receipts(f.keys()),h.eventStatus(id),elapsed);
    }
}
