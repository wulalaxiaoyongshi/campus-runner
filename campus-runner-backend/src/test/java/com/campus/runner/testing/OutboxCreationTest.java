package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.campus.runner.modules.timeout.support.TimeoutNoGenerator;
import java.time.LocalDateTime;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import static org.mockito.Mockito.doReturn;

@Import(OrderIdempotencyIntegrationTest.Config.class)
class OutboxCreationTest extends IntegrationTestBase {
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @Autowired AppOrderService orders;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired OutboxEventCreateService events;
    @MockitoSpyBean TimeoutNoGenerator numbers;

    private OutboxEvent event(String key, int attempt) {
        var cmd=new OutboxEventCreateCommand();
        cmd.setEventKey(key);
        cmd.setEventType("TC_EVENT");
        cmd.setAggregateType("TC");
        cmd.setAggregateId(1L);
        cmd.setMqTopic("TC");
        cmd.setPayload(Map.of("attempt",attempt));
        cmd.setScheduledTime(LocalDateTime.now().plusHours(attempt));
        return tx.execute(s -> events.createOrGetEvent(cmd));
    }
    private Map<String,Object> row(long id) {
        return db.queryForMap("SELECT * FROM outbox_event WHERE id=?",id);
    }

    @Test void replayDoesNotResetAnyStateOrChangePayload() {
        for(int state=0;state<=4;state++) {
            String key="TC:"+UUID.randomUUID();
            var original=event(key,1);
            assertEquals(1,db.update("UPDATE outbox_event SET event_status=?,version=5,retry_count=2 WHERE id=?",state,original.getId()));
            var before=row(original.getId());
            var again=event(" "+key+" ",2);
            assertEquals(original.getId(),again.getId());
            assertEquals(original.getEventNo(),again.getEventNo());
            assertEquals(state,again.getEventStatus());
            assertEquals(before,row(again.getId()));
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE event_key=?",Integer.class,key));
        }
    }
    @Test void tombstoneAndIndependentRepublishKey() {
        String key="TC:"+UUID.randomUUID();
        var first=event(key,1);
        var republish=event(key+":REPUBLISH",2);
        assertNotEquals(first.getId(),republish.getId());
        assertEquals(1,db.update("UPDATE outbox_event SET deleted=UNIX_TIMESTAMP() WHERE id=?",first.getId()));
        var before=row(first.getId());
        var next=event(key,3);
        assertNotEquals(first.getId(),next.getId());
        assertEquals(before,row(first.getId()));
        assertEquals(next.getId(),event(key,4).getId());
    }

    @Test void eventNumberCollisionIsNotAReplay() {
        String key="TC:"+UUID.randomUUID();
        var original=event(key,1);
        var before=row(original.getId());
        doReturn(original.getEventNo()).when(numbers).outboxEventNo();
        var ex=assertThrows(DuplicateKeyException.class,()->event(key+":OTHER",2));
        assertTrue(ex.getMostSpecificCause().getMessage().contains("uk_event_no_deleted"));
        assertEquals(before,row(original.getId()));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE event_key=?",Integer.class,key+":OTHER"));
    }

    @Test void taskNumberCollisionRollsBackEntireOrder() {
        var first=OrderFixture.prepare(db,tx,UUID.randomUUID().toString()).pendingOrder(orders);
        String no=db.queryForObject("SELECT task_no FROM order_timeout_task WHERE order_id=?",String.class,first.getOrderId());
        var next=OrderFixture.prepare(db,tx,UUID.randomUUID().toString());
        doReturn(no).when(numbers).orderTimeoutTaskNo();
        var ex=assertThrows(DuplicateKeyException.class,()->next.pendingOrder(orders));
        assertTrue(ex.getMostSpecificCause().getMessage().contains("uk_task_no_deleted"));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM campus_order WHERE user_id=?",Integer.class,next.user()));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=?",Integer.class,next.key()));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM price_quote WHERE id=? AND status=1 AND used_order_id IS NULL",Integer.class,next.quote()));
    }

    @Test void concurrentSameEventCommitsOneIdentity() throws Exception {
        String key="TC:"+UUID.randomUUID();
        var gate=new java.util.concurrent.CyclicBarrier(3);
        var pool=java.util.concurrent.Executors.newFixedThreadPool(3);
        try {
            var calls=new java.util.ArrayList<java.util.concurrent.Future<OutboxEvent>>();
            for(int i=0;i<3;i++) calls.add(pool.submit(()->tx.execute(s->{
                assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE event_key=?",Integer.class,key));
                try { gate.await(8,java.util.concurrent.TimeUnit.SECONDS); }
                catch (Exception e) { throw new IllegalStateException(e); }
                var result=event(key,1);
                assertFalse(s.isRollbackOnly());
                return result;
            })));
            var ids=new java.util.HashSet<Long>();
            for(var call:calls) ids.add(call.get(15,java.util.concurrent.TimeUnit.SECONDS).getId());
            assertEquals(1,ids.size());
            assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE event_key=?",Integer.class,key));
        } finally { pool.shutdownNow(); }
    }
}
