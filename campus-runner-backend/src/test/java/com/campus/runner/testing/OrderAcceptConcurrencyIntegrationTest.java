package com.campus.runner.testing;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.order.dto.RunnerOrderActionDTO;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.service.AppRunnerOrderService;
import com.campus.runner.modules.order.service.impl.AppRunnerOrderServiceImpl;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.*;
import java.util.function.IntFunction;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.annotation.Bean;
import org.apache.ibatis.session.SqlSessionFactory;

import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class, OrderAcceptConcurrencyIntegrationTest.Config.class})
class OrderAcceptConcurrencyIntegrationTest extends IntegrationTestBase {
    @TestConfiguration
    @MapperScan(basePackageClasses = FileResourceMapper.class)
    @Import(AppRunnerOrderServiceImpl.class)
    static class Config {
        @Bean AcceptSqlProbe acceptProbe(SqlSessionFactory factory) {
            var probe=new AcceptSqlProbe();
            factory.getConfiguration().addInterceptor(probe);
            return probe;
        }
    }

    @MockitoBean EtaCacheService etaCache;
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaFeedbackService unusedDeliveryFeedback;
    @Autowired AppOrderService orders;
    @Autowired AppRunnerOrderService acceptance;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired ObjectMapper json;
    @Autowired AcceptSqlProbe probe;

    record Runner(long user, String token, String request, int initialTotal) {
        String key(long order) { return "RUNNER_ORDER:ACCEPT:"+user+":"+order+":"+request; }
    }
    record Fixture(long order, String number, long orderVersion, long fundVersion, List<Runner> runners) {}
    static String uuid() { return UUID.randomUUID().toString(); }
    long number(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }

    Fixture paid(int runnerCount) {
        var owner = OrderFixture.prepare(db,tx,uuid());
        var created = owner.pendingOrder(orders);
        long order = created.getOrderId();
        owner.pay(orders,order);
        long version = number("SELECT version FROM campus_order WHERE id=? AND order_status=1 AND pay_status=1 AND fund_status=1 AND runner_id IS NULL",order);
        long fund = number("SELECT version FROM order_fund_record WHERE order_id=? AND fund_status=1 AND runner_id IS NULL",order);
        assertEquals(1,number("SELECT COUNT(*) FROM payment_record WHERE order_id=? AND pay_status=1",order));
        var runners = tx.execute(status -> {
            var result = new ArrayList<Runner>();
            for (int i=0;i<runnerCount;i++) {
                long user = OrderFixture.insert(db,"INSERT INTO sys_user(openid,runner_status) VALUES (?,2)",uuid());
                int initial = i%5;
                OrderFixture.insert(db,"INSERT INTO runner_profile(user_id,runner_no,real_name,phone,approved_time,total_orders) VALUES (?,?,'Fixture','13800000000',NOW(),?)",user,uuid(),initial);
                db.update("INSERT INTO runner_order_recommendation(recommendation_no,order_id,order_no,runner_id) VALUES (?,?,?,?)",uuid(),order,created.getOrderNo(),user);
                String token = SaTokenContextMockUtil.setMockContext(() -> {
                    StpKit.APP.login(user);
                    return StpKit.APP.getTokenValue();
                });
                result.add(new Runner(user,token,uuid(),initial));
            }
            return List.copyOf(result);
        });
        var totals=new java.util.HashMap<Long,Integer>();
        db.query("SELECT p.user_id,p.total_orders FROM runner_profile p JOIN runner_order_recommendation r ON r.runner_id=p.user_id WHERE r.order_id=?",
                (org.springframework.jdbc.core.RowCallbackHandler) row -> totals.put(row.getLong(1),row.getInt(2)),order);
        assertEquals(runners.size(),totals.size());
        runners.forEach(r->assertEquals(r.initialTotal,totals.get(r.user)));
        return new Fixture(order,created.getOrderNo(),version,fund,runners);
    }

    RunnerOrderActionVO accept(Fixture f,Runner runner) {
        var dto = new RunnerOrderActionDTO();
        dto.setRequestId(runner.request);
        return OrderFixture.authenticated(runner.user,runner.token,() -> acceptance.acceptOrder(f.order,dto));
    }
    long acceptKeys(Fixture f) {
        return number("SELECT COUNT(*) FROM idempotent_record WHERE biz_id=? AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'",f.order);
    }
    long events(Fixture f) {
        return number("SELECT COUNT(*) FROM outbox_event WHERE event_type='ETA_ORDER_RECALCULATE' AND aggregate_id=? AND event_payload->>'$.triggerType'='ORDER_ACCEPTED'",f.order);
    }
    void snapshot(Fixture f,Runner r,RunnerOrderActionVO result) throws Exception {
        String body=db.queryForObject("SELECT response_body FROM idempotent_record WHERE idempotent_key=? AND process_status=1 AND biz_id=?",String.class,r.key(f.order),f.order);
        assertEquals(result,json.readValue(body,RunnerOrderActionVO.class));
    }
    void verify(Fixture f,Runner winner,RunnerOrderActionVO result,int keys) throws Exception {
        assertEquals(f.order,result.getOrderId());
        assertEquals(f.number,result.getOrderNo());
        assertEquals(winner.user,result.getRunnerId());
        assertEquals(2,result.getOrderStatus());
        assertEquals(1,result.getPayStatus());
        assertEquals(1,result.getFundStatus());
        assertEquals(1,number("SELECT COUNT(*) FROM campus_order WHERE id=? AND runner_id=? AND version=? AND order_status=2 AND pay_status=1 AND fund_status=1 AND accept_time IS NOT NULL",f.order,winner.user,f.orderVersion+1));
        assertEquals(1,number("SELECT COUNT(*) FROM order_fund_record WHERE order_id=?",f.order));
        assertEquals(1,number("SELECT COUNT(*) FROM order_fund_record WHERE order_id=? AND runner_id=? AND fund_status=1 AND version=?",f.order,winner.user,f.fundVersion+1));
        assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",f.order));
        assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3 AND operator_type=2 AND operator_id=? AND from_status=1 AND to_status=2",f.order,winner.user));
        assertEquals(1,events(f));
        assertEquals(1,number("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_ACCEPTED' AND event_payload->>'$.operatorId'=?",f.order,Long.toString(winner.user)));
        assertEquals(keys,acceptKeys(f));
        snapshot(f,winner,result);
        var expected = new java.util.HashMap<Long,Integer>();
        for (Runner r:f.runners) expected.put(r.user,r.initialTotal+(r.user==winner.user?1:0));
        var rows=db.queryForList("""
                SELECT p.user_id,p.total_orders,r.recommend_status,r.version FROM runner_profile p
                JOIN runner_order_recommendation r ON r.runner_id=p.user_id WHERE r.order_id=?
                """,f.order);
        assertEquals(expected.size(),rows.size());
        for (var row:rows) {
            long user=((Number)row.get("user_id")).longValue();
            assertEquals(expected.remove(user),((Number)row.get("total_orders")).intValue());
            assertEquals(user==winner.user?3:4,((Number)row.get("recommend_status")).intValue());
            assertEquals(1,((Number)row.get("version")).intValue());
        }
        assertTrue(expected.isEmpty());
        System.out.printf("SQL_VERIFIED order=%d winner=%d orderVersion=%d fundVersion=%d runners=%d keys=%d log=1 eta=1 totalDelta=1%n",f.order,winner.user,f.orderVersion+1,f.fundVersion+1,rows.size(),keys);
    }

    record Sample(int index, RunnerOrderActionVO result, String outcome, Throwable failure, long nanos) {}
    record Round(List<Sample> samples,long wallNanos) {}
    interface Control { void run() throws Exception; }

    static String outcome(Throwable ex) {
        if (ex instanceof BusinessException b && ErrorCodeEnum.PARAM_ERROR.getCode().equals(b.getCode())
                && Set.of("订单已被其他跑腿员接走","订单已被接走或状态已发生变化").contains(b.getMessage())) return "rejected";
        return OrderIdempotencyIntegrationTest.classify(ex);
    }
    Round run(int size,IntFunction<RunnerOrderActionVO> action,Control controller) throws Exception {
        var pool=Executors.newFixedThreadPool(size);
        var ready=new CountDownLatch(size);
        var start=new CountDownLatch(1);
        var futures=new ArrayList<Future<Sample>>();
        try {
            for(int i=0;i<size;i++) {
                int index=i;
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    OrderIdempotencyIntegrationTest.await(start);
                    long begin=System.nanoTime();
                    try {
                        var value=action.apply(index);
                        return new Sample(index,value,"success",null,System.nanoTime()-begin);
                    } catch (RuntimeException ex) {
                        return new Sample(index,null,outcome(ex),ex,System.nanoTime()-begin);
                    }
                }));
            }
            OrderIdempotencyIntegrationTest.await(ready);
            long begin=System.nanoTime();
            start.countDown();
            controller.run();
            var samples=new ArrayList<Sample>();
            for(var future:futures) samples.add(future.get(45,TimeUnit.SECONDS));
            return new Round(samples,System.nanoTime()-begin);
        } finally {
            start.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(30,TimeUnit.SECONDS));
        }
    }

    void summarize(Fixture f,Round round,boolean replay) throws Exception {
        var counts=new TreeMap<String,Integer>();
        for(String key:List.of("success","rejected","deadlock","lockTimeout","poolTimeout","other")) counts.put(key,0);
        for(var sample:round.samples) {
            Runner runner=f.runners.get(replay?0:sample.index);
            counts.merge(sample.outcome,1,Integer::sum);
            System.out.printf("SAMPLE order=%d runner=%d request=%s initial=%d outcome=%s nanos=%d%n",
                    f.order,runner.user,runner.request,runner.initialTotal,sample.outcome,sample.nanos);
            if(sample.failure!=null && !sample.outcome.equals("rejected")) sample.failure.printStackTrace();
        }
        System.out.printf("AC_ROUND order=%d requests=%d wallNanos=%d counts=%s%n",f.order,round.samples.size(),round.wallNanos,counts);
        var successful=round.samples.stream().filter(s->s.result!=null).toList();
        assertFalse(successful.isEmpty(),counts.toString());
        Sample first=successful.getFirst();
        verify(f,f.runners.get(replay?0:first.index),first.result,1);
        assertTrue(successful.stream().allMatch(s->s.result.equals(first.result)));
        assertEquals(replay?round.samples.size():1,counts.get("success"),counts.toString());
        assertEquals(replay?0:round.samples.size()-1,counts.get("rejected"),counts.toString());
    }
    void compete(int size,boolean replay) throws Exception {
        Fixture f=paid(replay?1:size);
        summarize(f,run(size,i->accept(f,f.runners.get(replay?0:i)),()->{}),replay);
    }
    @Test void ac02() throws Exception { compete(2,false); }

    static List<Integer> differentRunnerSizes() {
        if(!Boolean.getBoolean("accept.formal")) return List.of(10,50,100);
        var sizes=new ArrayList<Integer>();
        sizes.addAll(java.util.Collections.nCopies(10,10));
        sizes.addAll(java.util.Collections.nCopies(20,50));
        sizes.addAll(java.util.Collections.nCopies(50,100));
        return sizes;
    }
    @ParameterizedTest @MethodSource("differentRunnerSizes")
    void ac04(int size) throws Exception { compete(size,false); }

    @ParameterizedTest @ValueSource(ints={2,10,50,100})
    void ac05(int size) throws Exception { compete(size,true); }

    @Test void ac06() throws Exception {
        var f=paid(1);
        Runner first=f.runners.getFirst();
        var a=accept(f,first);
        var next=new Runner(first.user,first.token,uuid(),first.initialTotal);
        var b=accept(f,next);
        assertEquals("接单成功",a.getActionDesc());
        assertEquals("订单已由当前跑腿员接单",b.getActionDesc());
        verify(f,first,a,2);
        assertEquals(a.getOrderId(),b.getOrderId());
        assertEquals(a.getRunnerId(),b.getRunnerId());
        assertEquals(a.getOrderStatus(),b.getOrderStatus());
        snapshot(f,next,b);
    }

    @Test void ac03() throws Exception {
        var f=paid(2);
        var reached=new CountDownLatch(2);
        var release=new CountDownLatch(1);
        var versions=new ConcurrentHashMap<Long,Long>();
        var affected=new ConcurrentLinkedQueue<Integer>();
        var round=run(2,i->probe.during((sql,statement,rows)->{
            if(!sql.startsWith("update campus_order ")) return;
            if(rows!=null) {
                affected.add(rows);
                System.out.printf("AC03 runner=%d affected=%d%n",f.runners.get(i).user,rows);
                return;
            }
            try(var q=statement.getConnection().prepareStatement("SELECT CONNECTION_ID(),version FROM campus_order WHERE id=?")) {
                q.setLong(1,f.order);
                try(var result=q.executeQuery()) {
                    assertTrue(result.next());
                    versions.put(result.getLong(1),result.getLong(2));
                    System.out.printf("AC03 connection=%d readVersion=%d boundUpdate=%s%n",result.getLong(1),result.getLong(2),statement);
                }
            }
            reached.countDown();
            OrderIdempotencyIntegrationTest.await(release);
        },()->accept(f,f.runners.get(i))),()->{
            try {
                OrderIdempotencyIntegrationTest.await(reached);
                assertEquals(2,versions.size());
                assertTrue(versions.values().stream().allMatch(v->v==f.orderVersion));
            } finally { release.countDown(); }
        });
        assertEquals(List.of(0,1),affected.stream().sorted().toList());
        summarize(f,round,false);
    }

    private static final class InjectedFailure extends RuntimeException {}
    @Test void ac07() throws Exception {
        var f=paid(1);
        var r=f.runners.getFirst();
        var beforeOrder=db.queryForMap("SELECT * FROM campus_order WHERE id=?",f.order);
        var beforeFund=db.queryForMap("SELECT * FROM order_fund_record WHERE order_id=?",f.order);
        var beforeProfile=db.queryForMap("SELECT * FROM runner_profile WHERE user_id=?",r.user);
        var beforeRecommendation=db.queryForMap("SELECT * FROM runner_order_recommendation WHERE order_id=?",f.order);
        try (var connection=db.getDataSource().getConnection()) {
            var observer=new JdbcTemplate(new org.springframework.jdbc.datasource.SingleConnectionDataSource(connection,true));
            long observerId=observer.queryForObject("SELECT CONNECTION_ID()",Long.class);
            checkRollback(f,r,beforeOrder,beforeFund,beforeProfile,beforeRecommendation,observer,observerId);
        }
        verify(f,r,accept(f,r),1);
    }

    private void checkRollback(Fixture f,Runner r,java.util.Map<String,Object> beforeOrder,
            java.util.Map<String,Object> beforeFund,java.util.Map<String,Object> beforeProfile,
            java.util.Map<String,Object> beforeRecommendation,JdbcTemplate observer,long observerId) {
        RuntimeException failure=assertThrows(RuntimeException.class,()->probe.during((sql,statement,affected)->{
            if(affected!=null || !sql.startsWith("update idempotent_record")) return;
            assertNotEquals(observerId,number("SELECT CONNECTION_ID()"));
            assertEquals(1,number("SELECT COUNT(*) FROM campus_order WHERE id=? AND runner_id=? AND version=?",f.order,r.user,f.orderVersion+1));
            assertEquals(1,number("SELECT COUNT(*) FROM order_fund_record WHERE order_id=? AND runner_id=? AND version=?",f.order,r.user,f.fundVersion+1));
            assertEquals(r.initialTotal+1,number("SELECT total_orders FROM runner_profile WHERE user_id=?",r.user));
            assertEquals(1,number("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",f.order));
            assertEquals(1,events(f));
            assertEquals(3,number("SELECT recommend_status FROM runner_order_recommendation WHERE order_id=?",f.order));
            assertEquals(0,number("SELECT process_status FROM idempotent_record WHERE idempotent_key=?",r.key(f.order)));
            System.out.printf("AC07 inside connection=%d order=%d winner=%d orderVersion=%d fundVersion=%d totalDelta=1 log=1 eta=1 recommendation=3 processing=1%n",
                number("SELECT CONNECTION_ID()"),f.order,r.user,f.orderVersion+1,f.fundVersion+1);
            throw new InjectedFailure();
        },()->accept(f,r)));
        Throwable root=failure;
        while(root.getCause()!=null) root=root.getCause();
        assertInstanceOf(InjectedFailure.class,root);
        assertEquals(beforeOrder,observer.queryForMap("SELECT * FROM campus_order WHERE id=?",f.order));
        assertEquals(beforeFund,observer.queryForMap("SELECT * FROM order_fund_record WHERE order_id=?",f.order));
        assertEquals(beforeProfile,observer.queryForMap("SELECT * FROM runner_profile WHERE user_id=?",r.user));
        assertEquals(beforeRecommendation,observer.queryForMap("SELECT * FROM runner_order_recommendation WHERE order_id=?",f.order));
        assertEquals(0,observer.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",Integer.class,f.order));
        assertEquals(0,observer.queryForObject("SELECT COUNT(*) FROM outbox_event WHERE aggregate_id=? AND event_type='ETA_ORDER_RECALCULATE' AND event_payload->>'$.triggerType'='ORDER_ACCEPTED'",Integer.class,f.order));
        assertEquals(0,observer.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE biz_id=? AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'",Integer.class,f.order));
        System.out.printf("AC07 rolledBack observer=%d order=%d orderVersion=%d fundVersion=%d keys=0 eta=0 log=0 profileRestored=true recommendationRestored=true%n",observerId,f.order,f.orderVersion,f.fundVersion);
    }

    @Test void ac08() throws Exception {
        var fixtures=List.of(paid(1),paid(1));
        var holding=new CountDownLatch(2);
        var release=new CountDownLatch(1);
        var connections=ConcurrentHashMap.<Long>newKeySet();
        var round=run(2,i->probe.during((sql,statement,affected)->{
            if(!sql.startsWith("update campus_order ") || affected==null) return;
            assertEquals(1,affected);
            long connection=number("SELECT CONNECTION_ID()");
            connections.add(connection);
            System.out.printf("AC08 holding connection=%d order=%d%n",connection,fixtures.get(i).order);
            holding.countDown();
            OrderIdempotencyIntegrationTest.await(release);
        },()->accept(fixtures.get(i),fixtures.get(i).runners.getFirst())),()->{
            try {
                OrderIdempotencyIntegrationTest.await(holding);
                assertEquals(2,connections.size());
            } finally { release.countDown(); }
        });
        for(var sample:round.samples) {
            assertNull(sample.failure);
            var f=fixtures.get(sample.index);
            verify(f,f.runners.getFirst(),sample.result,1);
        }
    }

    @Test void ac01() throws Exception {
        var f=paid(1);
        Runner runner=f.runners.getFirst();
        verify(f,runner,accept(f,runner),1);
    }
}
