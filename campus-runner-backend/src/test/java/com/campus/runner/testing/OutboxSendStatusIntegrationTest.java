package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.timeout.mq.DelayMessageSendResult;
import com.campus.runner.modules.timeout.mq.OrderTimeoutRocketMqConsumer;
import com.campus.runner.testing.PaymentTimeoutRaceIntegrationTest.Fixture;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class, PaymentTimeoutRaceIntegrationTest.Config.class,
        OutboxReliabilityIntegrationTest.Config.class})
class OutboxSendStatusIntegrationTest extends IntegrationTestBase {
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaCacheService etaCache;
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired OutboxSendRecorder sender;
    final PaymentTimeoutRaceIntegrationTest h = new PaymentTimeoutRaceIntegrationTest();
    private OrderTimeoutRocketMqConsumer listener;

    @BeforeEach void wire() {
        beans.autowireBean(h);
        listener = new OrderTimeoutRocketMqConsumer(h.consumer);
    }
    static Stream<Arguments> samples() {
        int rounds=Integer.getInteger("outbox.statusRounds",1);
        return Stream.of("FLUSH_DISK_TIMEOUT","FLUSH_SLAVE_TIMEOUT","SLAVE_NOT_AVAILABLE")
                .flatMap(status -> IntStream.rangeClosed(1,rounds).mapToObj(i -> Arguments.of(status,i)));
    }
    void scan(long event) { h.sqlProbe.scan(event, () -> h.publisher.publishDueEvents(10)); }
    private void dueRetry(long id) {
        assertEquals(1,h.db.update("UPDATE outbox_event SET next_retry_time=NOW(3)-INTERVAL 1 SECOND WHERE id=? AND event_status=2",id));
    }
    private MessageExt next(Fixture f) {
        var msg=sender.deliveries.remove();
        assertEquals(f.keys(),msg.getKeys());
        return msg;
    }
    private void send(long id,String status) {
        sender.during(new OutboxSendRecorder.Boundary(){
            @Override public String sendStatus(){return status;}
        },() -> scan(id));
    }
    private void verifyFailure(long event,int count,boolean dead,String status,String id) {
        var row=h.db.queryForMap("""
                SELECT event_status,retry_count,next_retry_time,fail_reason,published_time,rocketmq_message_id,
                       TIMESTAMPDIFF(MICROSECOND,update_time,next_retry_time) AS delay_us
                  FROM outbox_event WHERE id=?
                """,event);
        System.out.printf("OS_FAILURE event=%d evidence=%s%n",event,row);
        assertEquals(dead?3:2,((Number)row.get("event_status")).intValue());
        assertEquals(count,((Number)row.get("retry_count")).intValue());
        assertNull(row.get("published_time"));
        assertNull(row.get("rocketmq_message_id"));
        assertTrue(row.get("fail_reason").toString().contains(status),row.toString());
        if(id!=null) assertTrue(row.get("fail_reason").toString().contains(id),row.toString());
        if(dead) assertNull(row.get("next_retry_time"));
        else assertEquals(30_000_000L,((Number)row.get("delay_us")).longValue());
    }
    private void verifyPublished(long event,String messageId,int retries) {
        assertEquals(1,h.db.queryForObject("""
                SELECT COUNT(*) FROM outbox_event WHERE id=? AND event_status=1 AND rocketmq_message_id=?
                AND retry_count=? AND published_time IS NOT NULL AND fail_reason IS NULL
                """,Integer.class,event,messageId,retries));
    }

    @Test void os01() throws Exception {
        var f=h.pending();
        long event=h.event(f);
        send(event,"SEND_OK");
        verifyPublished(event,next(f).getMsgId(),0);
    }

    // OS02/03/04 cover the first outcome; OS06/07 check recovery and both actual simulated deliveries.
    @ParameterizedTest @MethodSource("samples")
    void statusThenRecovery(String status,int round) throws Exception {
        var f=h.pending();
        long event=h.event(f);
        h.due(f);
        send(event,status);
        var first=next(f);
        int initial=h.eventStatus(event);
        verifyFailure(event,1,false,status,first.getMsgId());
        assertEquals(1,sender.attempts(f.keys()));
        scan(event);
        assertEquals(1,sender.attempts(f.keys()));
        dueRetry(event);
        scan(event);
        listener.onMessage(first);
        var second=next(f);
        assertNotEquals(first.getMsgId(),second.getMsgId());
        verifyPublished(event,second.getMsgId(),1);
        listener.onMessage(second);
        int count=2;
        assertEquals(count,sender.receipts(f.keys()));
        assertEquals(count,sender.attempts(f.keys()));
        var state=h.state(h.db,f,"statusRecovery");
        h.terminal(f,state,false,1);
        assertEquals(f.initialTaskVersion()+2,PaymentTimeoutRaceIntegrationTest.n(state,"task_version"));
        System.out.printf("OS_ROUND status=%s round=%d event=%d task=%d order=%d initial=%d final=%d receipts=%d closeLogs=%d%n",
                status,round,event,f.task(),f.order(),initial,h.eventStatus(event),count,PaymentTimeoutRaceIntegrationTest.n(state,"close_logs"));
    }

    @ParameterizedTest
    @ValueSource(strings={"exception","nullResult","nullStatus","unknown","missingId","blankId","oversizeId"})
    void os05(String fault) throws Exception {
        var f=h.pending();
        long event=h.event(f);
        sender.during(new OutboxSendRecorder.Boundary() {
            @Override public void entering() {
                if(fault.equals("exception")) throw new IllegalStateException("test transport timeout");
            }
            @Override public DelayMessageSendResult reply(DelayMessageSendResult r) {
                switch(fault) {
                    case "nullResult" -> {return null;}
                    case "nullStatus" -> r.setSendStatus(null);
                    case "unknown" -> r.setSendStatus("UNRECOGNIZED");
                    case "missingId" -> r.setMessageId(null);
                    case "blankId" -> r.setMessageId(" ");
                    case "oversizeId" -> r.setMessageId("x".repeat(129));
                    default -> throw new AssertionError(fault);
                }
                return r;
            }
        },() -> scan(event));
        String reason=switch(fault) {
            case "exception" -> "test transport timeout";
            case "nullResult" -> "no SendResult";
            case "unknown" -> "sendStatus=UNRECOGNIZED";
            case "nullStatus" -> "sendStatus=null";
            default -> "sendStatus=SEND_OK";
        };
        verifyFailure(event,1,false,reason,null);
        if(!fault.equals("exception")) next(f);
        assertEquals(1,sender.attempts(f.keys()));
        assertEquals(fault.equals("exception")?0:1,sender.receipts(f.keys()));
    }

    @ParameterizedTest @ValueSource(strings={"SLAVE_NOT_AVAILABLE","FLUSH_DISK_TIMEOUT"})
    void os08(String status) throws Exception {
        var f=h.pending();
        long event=h.event(f);
        var receipts=new ArrayList<MessageExt>();
        int max=h.db.queryForObject("SELECT max_retry_count FROM outbox_event WHERE id=?",Integer.class,event);
        for(int attempt=1;attempt<=max;attempt++) {
            if(attempt>1) dueRetry(event);
            send(event,status);
            var uncertain=next(f);
            receipts.add(uncertain);
            verifyFailure(event,attempt,attempt==max,status,uncertain.getMsgId());
        }
        scan(event);
        assertEquals(max,sender.attempts(f.keys()));
        assertEquals(max,sender.receipts(f.keys()));
        PaymentTimeoutRaceIntegrationTest.columns(h.state(h.db,f,"uncertainDead"),0,
                "alerts","close_logs","consumptions","task_status");
        var admin=new OutboxReliabilityIntegrationTest();
        beans.autowireBean(admin);
        admin.wireFixtures();
        admin.recoverDeadTask(f);
        for(var receipt:receipts) listener.onMessage(receipt);
        var row=h.state(h.db,f,"afterAdminAndLateDeliveries");
        PaymentTimeoutRaceIntegrationTest.columns(row,1,"version","close_logs","system_closes");
        PaymentTimeoutRaceIntegrationTest.columns(row,2,"task_status","successful_consumptions");
        assertEquals(3,h.eventStatus(event));
    }
}
