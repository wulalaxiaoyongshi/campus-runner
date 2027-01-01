package com.campus.runner.testing;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.monitor.mapper.BusinessAlertMapper;
import com.campus.runner.modules.monitor.service.impl.BusinessAlertCreateServiceImpl;
import com.campus.runner.modules.monitor.support.MonitorAlertNoGenerator;
import com.campus.runner.modules.order.dto.MockPayOrderDTO;
import com.campus.runner.modules.order.service.AppOrderService;
import com.campus.runner.modules.order.vo.MockPayVO;
import com.campus.runner.modules.timeout.config.OrderTimeoutRocketMqProperties;
import com.campus.runner.modules.timeout.service.OrderTimeoutConsumeService;
import com.campus.runner.modules.timeout.service.OutboxEventPublishService;
import com.campus.runner.modules.timeout.service.impl.OutboxEventPublishServiceImpl;
import com.campus.runner.modules.timeout.scheduler.OutboxPublishScheduler;
import com.campus.runner.modules.timeout.mq.OrderTimeoutRocketMqConsumer;
import com.campus.runner.modules.timeout.service.impl.OrderTimeoutConsumeServiceImpl;
import com.campus.runner.modules.timeout.vo.OrderTimeoutConsumeResultVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@Import({OrderIdempotencyIntegrationTest.Config.class, PaymentTimeoutRaceIntegrationTest.Config.class})
class PaymentTimeoutRaceIntegrationTest extends IntegrationTestBase {
    @TestConfiguration
    @MapperScan(basePackageClasses={BusinessAlertMapper.class,com.campus.runner.modules.admin.mapper.AdminUserMapper.class,
            com.campus.runner.modules.log.mapper.AdminOperationLogMapper.class})
    @Import({OrderTimeoutConsumeServiceImpl.class, OrderTimeoutRocketMqProperties.class, OutboxEventPublishServiceImpl.class,
            BusinessAlertCreateServiceImpl.class, MonitorAlertNoGenerator.class,
            com.campus.runner.modules.timeout.service.impl.AdminOrderTimeoutServiceImpl.class,
            com.campus.runner.modules.log.service.impl.AdminOperationLogServiceImpl.class})
    static class Config {
        @Bean TimeoutPublisherHarness transport(){return new TimeoutPublisherHarness();}
        @Bean OutboxPublishScheduler scheduler(OutboxEventPublishService publisher,OrderTimeoutRocketMqProperties properties){
            return new OutboxPublishScheduler(publisher,properties);
        }
        @Bean TimeoutPublisherHarness.SqlProbe readProbe(SqlSessionFactory factory){
            var probe=new TimeoutPublisherHarness.SqlProbe();
            factory.getConfiguration().addInterceptor(probe);
            return probe;
        }
        @Bean AcceptSqlProbe timeoutProbe(SqlSessionFactory factory) {
            var probe=new AcceptSqlProbe();
            factory.getConfiguration().addInterceptor(probe);
            return probe;
        }
    }
    @MockitoBean DispatchCacheService dispatchCache;
    @MockitoBean EtaCacheService etaCache;
    @Autowired AppOrderService orders;
    @Autowired OrderTimeoutConsumeService consumer;
    @Autowired OrderTimeoutRocketMqProperties properties;
    @Autowired AcceptSqlProbe probe;
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;
    @Autowired ObjectMapper json;
    @Autowired OutboxEventPublishService publisher;
    @Autowired OutboxPublishScheduler scheduler;
    @Autowired TimeoutPublisherHarness transport;
    @Autowired TimeoutPublisherHarness.SqlProbe sqlProbe;
    @Autowired SqlSessionFactory sessionFactory;
    @Autowired com.campus.runner.modules.timeout.service.AdminOrderTimeoutService adminTimeout;

    record Fixture(OrderFixture owner,long order,long task,int initialTaskVersion,String request,
                   String topic,String tag,String keys,String payload) {
        MessageExt message(String brokerId,String businessKey) {
            var msg=new MessageExt();
            msg.setTopic(topic);
            msg.setTags(tag);
            msg.setKeys(businessKey);
            msg.setMsgId(brokerId);
            msg.setBody(payload.getBytes(StandardCharsets.UTF_8));
            return msg;
        }
        String payKey(){return "APP_ORDER:MOCK_PAY:"+owner.user()+":"+order+":"+request;}
    }
    static String uuid(){return UUID.randomUUID().toString();}
    Fixture pending() throws Exception {
        var owner=OrderFixture.prepare(db,tx,uuid());
        long order=owner.pendingOrder(orders).getOrderId();
        var f=db.queryForObject("""
                SELECT t.id,t.version,e.mq_topic,e.mq_tag,e.mq_keys,e.event_payload
                FROM order_timeout_task t JOIN outbox_event e ON e.id=t.outbox_event_id AND e.aggregate_id=t.id
                WHERE t.order_id=? AND t.task_status=0 AND e.event_type='ORDER_TIMEOUT_CREATED'
                """,(r,i)->new Fixture(owner,order,r.getLong(1),r.getInt(2),uuid(),r.getString(3),r.getString(4),r.getString(5),r.getString(6)),order);
        var payload=json.readTree(f.payload);
        assertEquals(f.task,payload.get("taskId").asLong());
        assertEquals(order,payload.get("orderId").asLong());
        return f;
    }
    void due(Fixture f){
        assertEquals(1,db.update("UPDATE order_timeout_task SET timeout_time=NOW(3)-INTERVAL 1 SECOND WHERE id=? AND task_status=0",f.task));
    }
    MockPayVO pay(Fixture f){
        var dto=new MockPayOrderDTO();
        dto.setRequestId(f.request);
        return f.owner.authenticated(()->orders.mockPay(f.order,dto));
    }
    OrderTimeoutConsumeResultVO consume(Fixture f) {
        return consumer.consume(f.message(uuid(),f.keys));
    }
    Map<String,Object> state(JdbcTemplate conn,Fixture f,String label) throws Exception {
        String sql=new ClassPathResource("payment-timeout-ledger.sql").getContentAsString(StandardCharsets.UTF_8);
        var row=conn.queryForMap(sql+" WHERE o.id=?",f.order);
        System.out.printf("LEDGER label=%s %s%n",label,row);
        return row;
    }
    static int n(Map<String,Object> row,String col){return ((Number)row.get(col)).intValue();}
    static void columns(Map<String,Object> row,int expected,String... cols){
        for(String col:cols) assertEquals(expected,n(row,col),col+" "+row);
    }
    void terminal(Fixture f,Map<String,Object> row,boolean paid,int messages) {
        columns(row,1,"version","eta_events","timeout_events");
        columns(row,paid?1:10,"order_status");
        columns(row,paid?1:3,"pay_status");
        columns(row,paid?1:4,"fund_status");
        columns(row,paid?1:0,"payments","good_payments","funds","good_funds","pay_logs","pay_keys");
        columns(row,paid?0:1,"close_logs","system_closes");
        columns(row,paid?6:2,"task_status");
        columns(row,messages,"consumptions","successful_consumptions");
        columns(row,0,"failed_consumptions");
        if(paid) assertEquals(1,db.queryForObject("""
                SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=? AND process_status=1
                AND response_body->>'$.orderId'=? AND response_body->>'$.payStatus'='1'
                """,Integer.class,f.payKey(),Long.toString(f.order)));
    }

    record Payment(MockPayVO value,String outcome) {}
    Payment attempt(Fixture f){
        try { return new Payment(pay(f),"paid"); }
        catch(BusinessException ex){
            if(ErrorCodeEnum.PARAM_ERROR.getCode().equals(ex.getCode()) &&
                    Set.of("当前订单状态不允许支付","订单状态已发生变化，无法支付").contains(ex.getMessage()))
                return new Payment(null,"rejected");
            throw ex;
        }
    }
    void checkRound(String mode,Fixture f,Payment pay,OrderTimeoutConsumeResultVO msg) throws Exception {
        var row=state(db,f,mode);
        boolean paid=n(row,"order_status")==1;
        System.out.printf("RETURN_STATE mode=%s order=%d serviceOrderStatus=%s committedOrderStatus=%d serviceTaskStatus=%s%n",
                mode,f.order,msg.getOrderStatus(),n(row,"order_status"),msg.getTaskStatus());
        System.out.printf("ROUND mode=%s order=%d task=%d pay=%s consumeSuccess=%s skipped=%s closed=%s message=%s%n",
                mode,f.order,f.task,pay.outcome,msg.getSuccess(),msg.getSkipped(),msg.getOrderClosed(),msg.getMessage());
        terminal(f,row,paid,1);
        columns(row,f.initialTaskVersion+2,"task_version");
        columns(row,0,"alerts","retry_count");
        assertEquals(paid,pay.value!=null);
        if(paid) assertEquals(f.order,pay.value.getOrderId());
        assertEquals(true,msg.getSuccess());
        assertEquals(paid,msg.getSkipped());
        assertEquals(!paid,msg.getOrderClosed());
        assertEquals(properties.getConsumerGroup()+":"+f.topic+":"+f.keys,msg.getConsumeKey());
    }

    static void waitFor(CountDownLatch latch) throws InterruptedException {
        assertTrue(latch.await(15,TimeUnit.SECONDS),"synchronization timed out");
    }
    static <T> T result(Future<T> future) throws Exception {
        try {return future.get(25,TimeUnit.SECONDS);}
        catch(ExecutionException ex){
            System.out.println("WORKER_EXCEPTION "+OrderIdempotencyIntegrationTest.classify(ex.getCause()));
            throw ex;
        }
    }
    void race(String mode) throws Exception {
        var f=pending();
        due(f);
        var ready=new CountDownLatch(2);
        var start=new CountDownLatch(1);
        var beforeSql=new CountDownLatch(2);
        var payGate=new CountDownLatch(1);
        var closeGate=new CountDownLatch(1);
        var hits=new ConcurrentHashMap<String,Long>();
        var connections=ConcurrentHashMap.<Long>newKeySet();
        var rows=new ConcurrentHashMap<String,Integer>();
        boolean controlled=!mode.equals("race");
        boolean payFirst=Set.of("payWins","pf08","pf09").contains(mode);
        var pool=Executors.newFixedThreadPool(2);
        try{
            var payFuture=pool.submit(()->{
                ready.countDown();waitFor(start);
                return controlled?probe.during(gate(f,"pay",payGate,beforeSql,hits,connections,rows),()->attempt(f)):attempt(f);
            });
            var closeFuture=pool.submit(()->{
                ready.countDown();waitFor(start);
                if(!controlled)return consume(f);
                var closeProbe=gate(f,"close",closeGate,beforeSql,hits,connections,rows);
                return probe.during((sql,st,count)->{
                    closeProbe.observe(sql,st,count);
                    if(mode.equals("pf08") && sql.startsWith("update campus_order ") && Integer.valueOf(0).equals(count))
                        inspectReads(f);
                },()->consume(f));
            });
            waitFor(ready);start.countDown();
            if(controlled){
                waitFor(beforeSql);
                assertEquals(2,connections.size());
                assertEquals(2,new HashSet<>(hits.values()).size());
                if(payFirst){
                    payGate.countDown(); result(payFuture); closeGate.countDown();
                }else{
                    closeGate.countDown();result(closeFuture); payGate.countDown();
                }
            }
            var payment=result(payFuture);
            var msg=result(closeFuture);
            checkRound(mode,f,payment,msg);
            if(controlled){
                assertEquals(payFirst?1:0,rows.get("pay"));
                assertEquals(mode.equals("closeWins")?1:0,rows.get("close"));
                if(mode.equals("pf09")){
                    assertNull(msg.getOrderStatus());
                    assertTrue(msg.getSkipped());assertFalse(msg.getOrderClosed());
                }
            }
        }finally{
            start.countDown(); payGate.countDown(); closeGate.countDown();
            pool.shutdownNow();
            assertTrue(pool.awaitTermination(20,TimeUnit.SECONDS));
        }
    }
    AcceptSqlProbe.Listener gate(Fixture f,String role,CountDownLatch release,CountDownLatch both,
            Map<String,Long> transactions,Set<Long> connections,Map<String,Integer> rows) {
        return (sql,statement,count)->{
            if(!sql.startsWith("update campus_order "))return;
            if(count!=null){
                rows.put(role,count);
                System.out.printf("UPDATE_RESULT order=%d role=%s rows=%d%n",f.order,role,count);
                return;
            }
            long conn=db.queryForObject("SELECT CONNECTION_ID()",Long.class);
            String held=role.equals("pay")?"idempotent_record":"order_timeout_task";
            long trx=db.queryForObject("""
                    SELECT DISTINCT l.engine_transaction_id FROM performance_schema.data_locks l
                    JOIN performance_schema.threads t ON t.thread_id=l.thread_id
                    WHERE t.processlist_id=CONNECTION_ID() AND l.object_schema=DATABASE()
                    AND l.object_name=? AND l.lock_type='TABLE'
                    """,Long.class,held);
            var old=db.queryForMap("SELECT order_status,pay_status,fund_status,version FROM campus_order WHERE id=?",f.order);
            columns(old,0,"order_status","pay_status","fund_status","version");
            transactions.put(role,trx);connections.add(conn);
            System.out.printf("BEFORE_UPDATE order=%d role=%s conn=%d trx=%d old=%s bound=%s%n",f.order,role,conn,trx,old,statement);
            both.countDown();
            waitFor(release);
        };
    }
    static Stream<Integer> raceRounds(){
        return java.util.stream.IntStream.range(0,Boolean.getBoolean("payment.formal")?100:1).boxed();
    }
    static Stream<Integer> sequentialRounds(){
        return java.util.stream.IntStream.range(0,Boolean.getBoolean("payment.formal")?20:1).boxed();
    }
    @ParameterizedTest @MethodSource("raceRounds")
    void pay03(int round) throws Exception {race("race");}
    @ParameterizedTest @ValueSource(strings={"payWins","closeWins"})
    void pay04(String mode) throws Exception {race(mode);}

    @ParameterizedTest @ValueSource(booleans={false,true})
    void pay05(boolean paid) throws Exception {
        var f=pending();
        if(paid)pay(f);
        due(f);
        String id=uuid();
        var first=consumer.consume(f.message(id,f.keys));
        assertEquals(true,first.getSuccess());
        assertEquals(!paid,first.getOrderClosed());
        var initial=state(db,f,"firstDelivery");
        terminal(f,initial,paid,1);
        for(String broker:List.of(id,uuid())){
            var replay=consumer.consume(f.message(broker,f.keys));
            assertTrue(replay.getSkipped());assertTrue(replay.getSuccess());assertFalse(replay.getOrderClosed());
            assertEquals(first.getConsumeKey(),replay.getConsumeKey());
            assertEquals(initial,state(db,f,"sameBusinessKey"));
        }
        var alternate=consumer.consume(f.message(uuid(),f.keys+":again"));
        assertTrue(alternate.getSkipped());assertTrue(alternate.getSuccess());assertFalse(alternate.getOrderClosed());
        assertNotEquals(first.getConsumeKey(),alternate.getConsumeKey());
        var after=state(db,f,"differentBusinessKey");
        terminal(f,after,paid,2);
        columns(after,n(initial,"task_version"),"task_version");
    }

    private static final class Injected extends RuntimeException {
        Injected(String where){super("phase4 injected before "+where);}
    }
    void differentConnection(JdbcTemplate observer) {
        assertNotEquals(observer.queryForObject("SELECT CONNECTION_ID()",Long.class),
                db.queryForObject("SELECT CONNECTION_ID()",Long.class));
    }
    void unchangedOrder(Fixture f,JdbcTemplate observer,Map<String,Object> before){
        assertEquals(before,observer.queryForMap("SELECT * FROM campus_order WHERE id=?",f.order));
    }
    @Test void pay06() throws Exception{
        var f=pending();
        var before=state(db,f,"beforePay");
        var order=db.queryForMap("SELECT * FROM campus_order WHERE id=?",f.order);
        try(var conn=db.getDataSource().getConnection()){
            var observer=new JdbcTemplate(new SingleConnectionDataSource(conn,true));
            var failure=assertThrows(RuntimeException.class,()->probe.during((sql,statement,count)->{
                if(count!=null || !sql.startsWith("update idempotent_record"))return;
                differentConnection(observer);
                var inside=state(db,f,"insidePay");
                columns(inside,1,"order_status","pay_status","fund_status","version","good_payments","good_funds","pay_logs","pay_keys");
                assertEquals(0,db.queryForObject("SELECT process_status FROM idempotent_record WHERE idempotent_key=?",Integer.class,f.payKey()));
                throw new Injected("pay success snapshot");
            },()->pay(f)));
            Throwable cause=failure;
            while(cause.getCause()!=null)cause=cause.getCause();
            assertInstanceOf(Injected.class,cause);
            unchangedOrder(f,observer,order);
            assertEquals(before,state(observer,f,"rolledBackPay"));
        }
        var paid=attempt(f);
        due(f);
        checkRound("retriedPayment",f,paid,consume(f));
    }
    @Test void pay07() throws Exception{
        var f=pending();
        due(f);
        var order=db.queryForMap("SELECT * FROM campus_order WHERE id=?",f.order);
        var original=f.message(uuid(),f.keys);
        try(var conn=db.getDataSource().getConnection()){
            var observer=new JdbcTemplate(new SingleConnectionDataSource(conn,true));
            var failed=probe.during((sql,statement,count)->{
                if(count!=null || !sql.startsWith("update mq_consume_record") || !sql.contains("consume_status = 1"))return;
                differentConnection(observer);
                var inside=state(db,f,"insideClose");
                columns(inside,10,"order_status");columns(inside,3,"pay_status");columns(inside,4,"fund_status");
                columns(inside,1,"close_logs","system_closes","consumptions","version");
                columns(inside,2,"task_status");columns(inside,0,"successful_consumptions");
                throw new Injected("consume success");
            },()->consumer.consume(original));
            assertFalse(failed.getSuccess());
            unchangedOrder(f,observer,order);
            var after=state(observer,f,"failedCompensation");
            columns(after,0,"version","order_status","pay_status","fund_status","close_logs","payments","funds","successful_consumptions");
            columns(after,3,"task_status");
            columns(after,1,"retry_count","failed_consumptions","consumptions","alerts");
            assertEquals(1,observer.queryForObject("""
                    SELECT COUNT(*) FROM mq_consume_record WHERE consume_key=? AND consume_status=2 AND fail_reason IS NOT NULL
                    """,Integer.class,failed.getConsumeKey()));
        }
        var again=consumer.consume(original);
        assertTrue(again.getSuccess());
        assertTrue(again.getOrderClosed());
        var finalRow=state(db,f,"retriedClose");
        terminal(f,finalRow,false,1);
        columns(finalRow,1,"retry_count","alerts");
        columns(finalRow,f.initialTaskVersion+3,"task_version");
    }

    @Test void pay08() throws Exception{
        var f=pending();
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM order_timeout_task WHERE id=? AND timeout_time>NOW(3)+INTERVAL 3 SECOND",Integer.class,f.task));
        var early=consume(f);
        var first=state(db,f,"early");
        System.out.printf("EARLY order=%d key=%s success=%s skipped=%s closed=%s%n",f.order,early.getConsumeKey(),early.getSuccess(),early.getSkipped(),early.getOrderClosed());
        assertTrue(early.getSkipped());assertFalse(early.getOrderClosed());
        columns(first,0,"order_status","version","task_status","close_logs","payments","funds");
        due(f);
        var delivered=consume(f);
        var second=state(db,f,"dueAfterEarly");
        System.out.printf("DUE_REPLAY order=%d key=%s success=%s skipped=%s closed=%s%n",f.order,delivered.getConsumeKey(),delivered.getSuccess(),delivered.getSkipped(),delivered.getOrderClosed());
        assertEquals(early.getConsumeKey(),delivered.getConsumeKey());
        assertAll("a due unpaid order must close on redelivery",
                ()->assertTrue(delivered.getOrderClosed(),"due redelivery must perform the close"),
                ()->terminal(f,second,false,1));
    }

    static Stream<Integer> fixRounds(){
        return java.util.stream.IntStream.range(0,Boolean.getBoolean("timeout.fixFormal")?30:1).boxed();
    }
    long event(Fixture f){return db.queryForObject("SELECT outbox_event_id FROM order_timeout_task WHERE id=?",Long.class,f.task);}
    int eventStatus(long id){return db.queryForObject("SELECT event_status FROM outbox_event WHERE id=?",Integer.class,id);}
    MessageExt original(Fixture f){
        long id=event(f);
        publisher.publishOne(id);
        assertEquals(1,eventStatus(id));
        var msg=transport.deliveries.remove();
        assertEquals(f.keys,msg.getKeys());
        return msg;
    }
    void scan(long id){sqlProbe.scan(id,scheduler::publishOutboxEvents);}
    void advance(Fixture f){
        // Advance both persisted deadlines by the same amount; no production checks are bypassed.
        tx.executeWithoutResult(s->{
            due(f);
            assertEquals(1,db.update("UPDATE outbox_event SET next_retry_time=NOW(3)-INTERVAL 1 SECOND,scheduled_time=NOW(3)-INTERVAL 1 SECOND WHERE id=?",event(f)));
        });
    }
    void early(Fixture f,MessageExt message) throws Exception{
        var res=consumer.consume(message);
        assertTrue(res.getSuccess());assertTrue(res.getSkipped());assertFalse(res.getOrderClosed());
        var row=state(db,f,"deferred");
        columns(row,0,"order_status","version","task_status","consumptions","retry_count","close_logs","alerts");
        long id=event(f);
        assertEquals(1,db.queryForObject("""
            SELECT COUNT(*) FROM outbox_event e JOIN order_timeout_task t ON t.outbox_event_id=e.id
            WHERE e.id=? AND e.event_status=0 AND e.mq_keys=? AND e.next_retry_time>=t.timeout_time
              AND e.scheduled_time=t.timeout_time AND e.published_time IS NOT NULL
            """,Integer.class,id,f.keys));
    }
    void verifyFix(Fixture f,String mode,boolean paid,int expectedAttempts) throws Exception{
        var row=state(db,f,mode);
        terminal(f,row,paid,1);
        columns(row,0,"retry_count","alerts");
        int attempts=transport.sends.get(f.keys)-1; // exclude the initial PUBLISHED delivery
        assertEquals(expectedAttempts,attempts);
        System.out.printf("FIXROUND mode=%s order=%d task=%d event=%d attempts=%d paid=%s closes=%d logs=%d%n",
                mode,f.order,f.task,event(f),attempts,paid,n(row,"system_closes"),n(row,"close_logs"));
    }
    @ParameterizedTest @MethodSource("fixRounds") void pf02(int round) throws Exception{
        var f=pending(); var msg=original(f);
        early(f,msg);advance(f);
        assertTrue(consumer.consume(msg).getOrderClosed());
        verifyFix(f,"sameKey",false,0);
    }
    @ParameterizedTest @MethodSource("fixRounds") void pf03(int round) throws Exception{
        var f=pending();var msg=original(f);
        for(int i=0;i<3;i++)early(f,msg);
        advance(f);
        assertTrue(consumer.consume(msg).getOrderClosed());
        verifyFix(f,"severalEarly",false,0);
    }
    @ParameterizedTest @MethodSource("fixRounds") void pf04(int round) throws Exception{
        var f=pending();var msg=original(f);
        early(f,msg);pay(f);advance(f);
        assertTrue(consumer.consume(msg).getSkipped());
        verifyFix(f,"payWhileDeferred",true,0);
    }
    @ParameterizedTest @MethodSource("fixRounds") void pf05(int round) throws Exception{
        var f=pending();early(f,original(f));long id=event(f);
        scan(id);assertTrue(transport.deliveries.isEmpty());
        advance(f);
        transport.failNext=true;
        scan(id);assertEquals(2,eventStatus(id));assertTrue(transport.deliveries.isEmpty());
        scan(id);assertTrue(transport.deliveries.isEmpty());
        db.update("UPDATE outbox_event SET next_retry_time=NOW(3)-INTERVAL 1 SECOND WHERE id=?",id);
        scan(id);assertEquals(1,eventStatus(id));
        var emitted=transport.deliveries.remove();
        assertEquals(f.keys,emitted.getKeys());
        new OrderTimeoutRocketMqConsumer(consumer).onMessage(emitted);
        scan(id);assertTrue(transport.deliveries.isEmpty());
        verifyFix(f,"outboxRecovery",false,2);
    }
    @ParameterizedTest @MethodSource("fixRounds") void pf06(int round) throws Exception{
        var f=pending();var msg=original(f);early(f,msg);advance(f);
        long id=event(f);
        var pool=Executors.newFixedThreadPool(2);
        var ready=new CyclicBarrier(2);
        try{
            var recovered=pool.submit(()->{scan(id);var emitted=transport.deliveries.remove();
                ready.await(10,TimeUnit.SECONDS);return consumer.consume(emitted);});
            var redelivery=pool.submit(()->{ready.await(10,TimeUnit.SECONDS);return consumer.consume(msg);});
            var results=List.of(result(recovered),result(redelivery));
            assertTrue(results.stream().allMatch(r->r.getSuccess()));
            assertEquals(1,results.stream().filter(r->r.getOrderClosed()).count());
            assertEquals(1,results.stream().filter(r->r.getSkipped()).count());
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(15,TimeUnit.SECONDS));}
        verifyFix(f,"competingDelivery",false,1);
    }
    @Test void pf10() throws Exception{
        var f=pending();
        var msg=original(f);
        var listener=new OrderTimeoutRocketMqConsumer(consumer);
        listener.onMessage(msg);
        columns(state(db,f,"listenerDeferred"),0,"consumptions","retry_count");
        advance(f);
        probe.during((sql,st,count)->{
            if(count==null && sql.startsWith("update mq_consume_record") && sql.contains("consume_status = 1"))
                throw new IllegalStateException("PF10 consume failure");
        },()->{listener.onMessage(msg);return null;});
        columns(state(db,f,"listenerFailureReturnedNormally"),1,"retry_count","failed_consumptions","alerts");
        listener.onMessage(msg);
        listener.onMessage(msg);
        terminal(f,state(db,f,"listenerCompletedAndSkipped"),false,1);
        var missing=pending();var second=original(missing);
        db.update("UPDATE outbox_event SET event_status=3 WHERE id=?",event(missing));
        var ex=assertThrows(RuntimeException.class,()->listener.onMessage(second));
        assertTrue(ex.getMessage().contains("到期投递安排"));
        columns(state(db,missing,"handoffNotAcknowledged"),0,"consumptions","retry_count","alerts","close_logs");
    }
    @Test void tolerance() throws Exception {
        var f=pending();
        db.update("UPDATE order_timeout_task SET timeout_time=NOW(3)+INTERVAL 4 SECOND WHERE id=?",f.task);
        assertTrue(consume(f).getSkipped());
        columns(state(db,f,"outsideThreeSeconds"),0,"close_logs","consumptions","task_status");
        db.update("UPDATE order_timeout_task SET timeout_time=NOW(3)+INTERVAL 2 SECOND WHERE id=?",f.task);
        assertTrue(consume(f).getOrderClosed());
        long micros=db.queryForObject("""
            SELECT TIMESTAMPDIFF(MICROSECOND,l.create_time,t.timeout_time)
            FROM order_status_log l JOIN order_timeout_task t ON t.order_id=l.order_id
            WHERE l.order_id=? AND l.event_type=11
            """,Long.class,f.order);
        assertTrue(micros>0 && micros<=3_000_000,"close log vs deadline "+micros);
        System.out.printf("TOLERANCE order=%d closeBeforeDeadlineMicros=%d%n",f.order,micros);
    }

    @Test void pf08() throws Exception {race("pf08");}
    @Test void pf09() throws Exception {race("pf09");}

    void inspectReads(Fixture f) throws Exception{
        var mapperType=com.campus.runner.modules.order.mapper.CampusOrderMapper.class;
        var cfg=sessionFactory.getConfiguration();
        assertNull(cfg.getMappedStatement(mapperType.getName()+".selectById").getCache());
        var template=new org.mybatis.spring.SqlSessionTemplate(sessionFactory);
        var mapper=template.getMapper(mapperType);
        var physical=new ArrayList<String>();
        sqlProbe.observe(physical,()->{
            assertEquals(0,mapper.selectById(f.order).getOrderStatus());
            assertEquals(1,physical.size(),"UPDATE must flush the previous first-level cache");
            assertEquals(0,mapper.selectById(f.order).getOrderStatus());
            assertEquals(1,physical.size(),"second call hits first-level cache");
            template.clearCache();
            assertEquals(0,mapper.selectById(f.order).getOrderStatus());
            assertEquals(2,physical.size(),"fresh query still uses RR snapshot");
            try(var session=sessionFactory.openSession()){
                assertEquals(0,session.getMapper(mapperType).selectById(f.order).getOrderStatus());
            }
            assertEquals(3,physical.size());
            return null;
        });
        assertEquals(0,db.queryForObject("SELECT order_status FROM campus_order WHERE id=?",Integer.class,f.order));
        assertEquals(1,db.queryForObject("SELECT order_status FROM campus_order WHERE id=? FOR SHARE",Integer.class,f.order));
        try(var conn=db.getDataSource().getConnection()){
            var other=new JdbcTemplate(new SingleConnectionDataSource(conn,true));
            differentConnection(other);
            assertEquals(1,other.queryForObject("SELECT order_status FROM campus_order WHERE id=?",Integer.class,f.order));
        }
        System.out.printf("CACHE order=%d scope=%s namespaceCache=absent executions=%d sql=%s repeat=hit clear=0 newSession=0 jdbcSnapshot=0 currentRead=1 independent=1%n",
                f.order,cfg.getLocalCacheScope(),physical.size(),physical.getFirst());
    }

    @Test void legacyWaitingSuccess() throws Exception {
        var f=pending();var message=original(f);
        var k=properties.getConsumerGroup()+":"+f.topic+":"+f.keys;
        var mapper=new org.mybatis.spring.SqlSessionTemplate(sessionFactory).getMapper(
                com.campus.runner.modules.timeout.mapper.MqConsumeRecordMapper.class);
        tx.executeWithoutResult(s->{
            assertEquals(1,mapper.tryInsertProcessing(properties.getConsumerGroup(),f.topic,f.tag,
                    message.getMsgId(),f.keys,k,"ORDER_TIMEOUT_TASK",f.task,"legacy fixture"));
            assertEquals(1,mapper.markSuccess(k));
        });
        due(f);assertTrue(consumer.consume(message).getOrderClosed());
        verifyFix(f,"legacyWaitingSuccess",false,0);
    }
    @Test void adminRecovery() throws Exception {
        var f=pending();var msg=original(f);early(f,msg);
        long originalId=event(f);
        // A distinct past instant restricts the real admin time window to this fixture.
        var window=java.time.LocalDateTime.of(2001,1,1,0,0).plusSeconds(f.task);
        db.update("UPDATE order_timeout_task SET timeout_time=?,next_retry_time=? WHERE id=?",window,window,f.task);
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM order_timeout_task WHERE timeout_time=?",Integer.class,window));
        var passwordHash=new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(uuid());
        long admin=tx.execute(s->OrderFixture.insert(db,"INSERT INTO admin_user(username,password,real_name,super_admin_flag) VALUES (?,?, 'Timeout Fixture',0)",uuid(),passwordHash));
        var req=new com.campus.runner.modules.timeout.dto.TimeoutCompensationScanRequest();
        req.setRequestId(uuid());req.setBeginTime(window);req.setEndTime(window);
        var result=cn.dev33.satoken.context.mock.SaTokenContextMockUtil.setMockContext(()->{
            com.campus.runner.common.auth.StpKit.ADMIN.login(admin);
            return adminTimeout.compensationScan(req);
        });
        assertEquals(List.of(f.task),result.getTaskIds());assertEquals(1,result.getRepublishedCount());
        long revised=event(f);assertNotEquals(originalId,revised);
        scan(revised);var delivery=transport.deliveries.remove();
        assertNotEquals(msg.getKeys(),delivery.getKeys());assertTrue(delivery.getKeys().contains(req.getRequestId()));
        assertTrue(consumer.consume(delivery).getOrderClosed());
        req.setRequestId(uuid());
        var drained=cn.dev33.satoken.context.mock.SaTokenContextMockUtil.setMockContext(()->{
            com.campus.runner.common.auth.StpKit.ADMIN.login(admin);
            return adminTimeout.compensationScan(req);
        });
        assertEquals(0,drained.getScannedCount());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=11",Integer.class,f.order));
        System.out.printf("ADMIN task=%d sourceEvent=%d newEvent=%d originalKey=%s scanKey=%s afterCloseCandidates=0%n",f.task,originalId,revised,msg.getKeys(),delivery.getKeys());
    }
    @Test void competingScanners() throws Exception {
        var f=pending();early(f,original(f));advance(f);
        long id=event(f);
        var gate=new CyclicBarrier(2);
        var pool=Executors.newFixedThreadPool(2);
        try{
            Callable<Boolean> scan=()->{gate.await(10,TimeUnit.SECONDS);scan(id);return true;};
            var a=pool.submit(scan);var b=pool.submit(scan);result(a);result(b);
        }finally{pool.shutdownNow();assertTrue(pool.awaitTermination(15,TimeUnit.SECONDS));}
        assertEquals(1,transport.deliveries.size());
        assertTrue(consumer.consume(transport.deliveries.remove()).getOrderClosed());
        verifyFix(f,"competingScanners",false,1);
    }

    void sequential(String mode) throws Exception {
        var f=pending();
        if(mode.equals("payFirst")){
            var paid=attempt(f);
            assertNotNull(paid.value);
            due(f);
            checkRound(mode,f,paid,consume(f));
        }else{
            due(f);
            var msg=consume(f);
            assertEquals(true,msg.getOrderClosed());
            checkRound(mode,f,attempt(f),msg);
        }
    }
    @ParameterizedTest @MethodSource("sequentialRounds")
    void pay01(int round) throws Exception {sequential("payFirst");}
    @ParameterizedTest @MethodSource("sequentialRounds")
    void pay02(int round) throws Exception {sequential("closeFirst");}
}
