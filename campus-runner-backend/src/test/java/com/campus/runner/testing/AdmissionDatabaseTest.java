package com.campus.runner.testing;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import com.campus.runner.common.auth.*;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.order.admission.*;
import com.campus.runner.modules.order.dto.RunnerOrderActionDTO;
import com.campus.runner.modules.order.service.*;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class,OrderAcceptConcurrencyIntegrationTest.Config.class,
        AdmissionConfiguration.class, SimpleMeterRegistry.class})
@TestPropertySource(properties={"campus.accept.semaphore=true","campus.accept.permits=1",
        "campus.accept.batch-recommendations=true"})
class AdmissionDatabaseTest extends IntegrationTestBase {
    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatch;
    @MockitoBean EtaFeedbackService feedback;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired AppOrderService orders;
    @Autowired AppRunnerOrderService service;
    @Autowired AcceptAdmission gate;
    @Autowired AcceptSqlProbe probe;
    @Autowired SimpleMeterRegistry metrics;
    long order;
    String key;
    long[] ids;
    String[] tokens;

    @BeforeEach void setup(){
        var owner=OrderFixture.prepare(db,tx,UUID.randomUUID().toString());
        order=owner.pendingOrder(orders).getOrderId();
        owner.pay(orders,order);
        key=UUID.randomUUID().toString();
        ids=new long[5];
        tokens=new String[5];
        tx.executeWithoutResult(status->{
            for(int i=0;i<5;i++){
                long id=OrderFixture.insert(db,"INSERT INTO sys_user(openid,runner_status) VALUES (?,2)",UUID.randomUUID().toString());
                ids[i]=id;
                db.update("INSERT INTO runner_profile(user_id,runner_no,real_name,phone,approved_time,total_orders) VALUES (?,UUID(),'Fixture','13800000000',NOW(),0)",id);
                db.update("INSERT INTO runner_order_recommendation(recommendation_no,order_id,order_no,runner_id,recommend_status) SELECT UUID(),id,order_no,?,? FROM campus_order WHERE id=?",id,new int[]{0,0,1,2,4}[i],order);
                tokens[i]=SaTokenContextMockUtil.setMockContext(()->{
                    StpKit.APP.login(id);
                    return StpKit.APP.getTokenValue();
                });
            }
        });
    }

    RunnerOrderActionVO accept(int i,String request) {
        LoginUserContext.set(LoginUser.builder().userType(LoginUserTypeEnum.APP_USER.getCode()).userId(ids[i]).build());
        try {
            var dto=new RunnerOrderActionDTO();
            dto.setRequestId(request);
            return OrderFixture.authenticated(ids[i],tokens[i],()->gate.execute(order,()->service.acceptOrder(order,dto)).getData());
        } finally { LoginUserContext.clear(); }
    }

    private String states() {
        return db.queryForObject("SELECT GROUP_CONCAT(CONCAT(recommend_status,':',version) ORDER BY runner_id) FROM runner_order_recommendation WHERE order_id=?",String.class,order);
    }

    @Test void concurrentIgnoreAndOtherOrderSurviveBatch() {
        var another=OrderFixture.prepare(db,tx,UUID.randomUUID().toString());
        long second=another.pendingOrder(orders).getOrderId();
        another.pay(orders,second);
        assertEquals(1,db.update("INSERT INTO runner_order_recommendation(recommendation_no,order_id,order_no,runner_id,recommend_status) SELECT UUID(),id,order_no,?,0 FROM campus_order WHERE id=?",ids[1],second));
        var writes=new java.util.concurrent.atomic.AtomicInteger();
        var result=probe.during((sql,statement,n)->{
            if(n!=null || !sql.startsWith("update runner_order_recommendation") || writes.incrementAndGet()!=2)return;
            var independent=new TransactionTemplate(tx.getTransactionManager());
            independent.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            independent.executeWithoutResult(status->assertEquals(1,db.update(
                    "UPDATE runner_order_recommendation SET recommend_status=2,version=version+1 WHERE order_id=? AND runner_id=? AND recommend_status=0",order,ids[1])));
        },()->accept(0,key));
        assertEquals(ids[0],result.getRunnerId());
        assertEquals(2,writes.get());
        assertEquals("3:1,2:1,4:1,2:0,4:0",states());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM runner_order_recommendation WHERE order_id=? AND runner_id=? AND recommend_status=0 AND version=0",Integer.class,second,ids[1]));
    }

    @Test void cacheFailureAfterWritesRestoresOwnership() {
        org.mockito.Mockito.doAnswer(call->{
            assertEquals(java.util.Set.of(ids[0],ids[1],ids[2],ids[3],ids[4]),call.getArgument(0,java.util.Set.class));
            assertEquals("3:1,4:1,4:1,2:0,4:0",states());
            assertEquals(ids[0],db.queryForObject("SELECT runner_id FROM order_fund_record WHERE order_id=?",Long.class,order));
            throw new org.springframework.data.redis.RedisConnectionFailureException("eviction");
        }).when(dispatch).evictRecommendationPages(org.mockito.ArgumentMatchers.anySet());
        assertThrows(org.springframework.data.redis.RedisConnectionFailureException.class,()->accept(0,key));
        assertEquals("0:0,0:0,1:0,2:0,4:0",states());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM campus_order o JOIN order_fund_record f ON f.order_id=o.id WHERE o.id=? AND o.runner_id IS NULL AND f.runner_id IS NULL AND o.order_status=1 AND o.version=1 AND f.version=0",Integer.class,order));
        assertEquals(0,db.queryForObject("SELECT total_orders FROM runner_profile WHERE user_id=?",Integer.class,ids[0]));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE biz_id=? AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'",Integer.class,order));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",Integer.class,order));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_ACCEPTED'",Integer.class,order));
        assertEquals(1,metrics.get("accept.permits.available").gauge().value());
    }

    @Test void rollbackRestoresWholeBatchAndPermit() {
        var failure=assertThrows(RuntimeException.class,()->probe.during((sql,s,n)->{
            if(n==null && sql.startsWith("update idempotent_record")){
                assertEquals("3:1,4:1,4:1,2:0,4:0",states());
                throw new IllegalStateException("after-batch");
            }
        },()->accept(0,key)));
        assertTrue(org.springframework.core.NestedExceptionUtils.getMostSpecificCause(failure).getMessage().contains("after-batch"));
        assertEquals("0:0,0:0,1:0,2:0,4:0",states());
        assertEquals(1,metrics.get("accept.permits.available").gauge().value());
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE biz_id=? AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'",Integer.class,order));
        assertEquals(ids[0],accept(0,key).getRunnerId());
        assertEquals("3:1,4:1,4:1,2:0,4:0",states());
    }

    @Test void replayIsolationAndHashMismatch() {
        var won=accept(0,key);
        assertEquals(won.getRunnerId(),accept(0,key).getRunnerId());
        assertEquals(won.getRunnerId(),accept(0,UUID.randomUUID().toString()).getRunnerId());
        assertTrue(assertThrows(BusinessException.class,()->accept(1,key)).getMessage().contains("其他跑腿员"));
        // DTO only has requestId. Simulate a different persisted digest only in this synthetic row.
        String id="RUNNER_ORDER:ACCEPT:"+ids[0]+":"+order+":"+key;
        String digest=db.queryForObject("SELECT request_hash FROM idempotent_record WHERE idempotent_key=?",String.class,id);
        assertEquals(1,db.update("UPDATE idempotent_record SET request_hash=REPEAT('0',64) WHERE idempotent_key=?",id));
        try {
            assertTrue(assertThrows(BusinessException.class,()->accept(0,key)).getMessage().contains("参数不一致"));
        } finally {db.update("UPDATE idempotent_record SET request_hash=? WHERE idempotent_key=?",digest,id);}
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",Integer.class,order));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_ACCEPTED'",Integer.class,order));
        assertEquals(1,metrics.get("accept.permits.available").gauge().value());
    }
}
