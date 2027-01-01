package com.campus.runner.testing;

import com.campus.runner.common.auth.*;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.order.dto.*;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.*;
import org.springframework.test.context.TestPropertySource;
import java.util.UUID;
import java.util.concurrent.*;
import static java.util.concurrent.TimeUnit.*;
import static org.junit.jupiter.api.Assertions.*;

/** Re-run the unmodified rollback (Q07) and replay/hash (Q12) contract with the queue enabled. */
@TestPropertySource(properties={"campus.accept.max-waiters=1","campus.accept.wait-ms=5000"})
class WaitingAdmissionDatabaseTest extends AdmissionDatabaseTest {
    @Test void q09CanceledBeforeAdmission() throws Exception { race(true); }
    @Test void q11DifferentOrdersCommit() throws Exception { race(false); }

    private void race(boolean cancel) throws Exception {
        var other=OrderFixture.prepare(db,tx,UUID.randomUUID().toString());
        long next=other.pendingOrder(orders).getOrderId();
        other.pay(orders,next);
        var dto=new RunnerOrderActionDTO();
        dto.setRequestId(UUID.randomUUID().toString());
        var entered=new CountDownLatch(1);
        var resume=new CountDownLatch(1);
        var pool=(HikariDataSource)db.getDataSource();
        try(var workers=Executors.newFixedThreadPool(2)) {
            var first=workers.submit(()->probe.during((sql,s,n)->{
                if(n!=null && n==1 && sql.startsWith("update campus_order")) {
                    entered.countDown();
                    assertTrue(resume.await(8,SECONDS));
                }
            },()->accept(0,key)));
            Future<RunnerOrderActionVO> second;
            try {
                assertTrue(entered.await(5,SECONDS));
                second=workers.submit(()->{
                    LoginUserContext.set(LoginUser.builder().userType(LoginUserTypeEnum.APP_USER.getCode()).userId(ids[1]).build());
                    try {
                        return OrderFixture.authenticated(ids[1],tokens[1],()->gate.execute(next,()->service.acceptOrder(next,dto)).getData());
                    } finally {LoginUserContext.clear();}
                });
                long until=System.nanoTime()+SECONDS.toNanos(2);
                var depth=metrics.get("accept.queue.depth").gauge();
                while(depth.value()==0 && System.nanoTime()<until) MILLISECONDS.sleep(2);
                assertEquals(1,depth.value());
                assertEquals(1,pool.getHikariPoolMXBean().getActiveConnections(),"waiter borrowed a connection");
                assertFalse(second.isDone());
                if(cancel) {
                    var why=new UserCancelOrderDTO();
                    why.setRequestId(UUID.randomUUID().toString());
                    why.setCancelReasonType(1);
                    why.setCancelReason("Q09");
                    other.authenticated(()->orders.cancelOrder(next,why));
                }
            } finally {resume.countDown();}
            assertEquals(ids[0],first.get(5,SECONDS).getRunnerId());
            if(cancel) {
                var error=assertThrows(ExecutionException.class,()->second.get(5,SECONDS)).getCause();
                assertInstanceOf(BusinessException.class,error);
                assertEquals("当前订单状态不允许接单",error.getMessage());
            } else assertEquals(ids[1],second.get(5,SECONDS).getRunnerId());
        }
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM campus_order o JOIN order_fund_record f ON o.id=f.order_id WHERE o.id=? AND o.order_status=? AND COALESCE(o.runner_id,0)=? AND COALESCE(f.runner_id,0)=?",Integer.class,next,cancel?7:2,cancel?0:ids[1],cancel?0:ids[1]));
        assertEquals(cancel?0:1,db.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE biz_id=? AND idempotent_key LIKE 'RUNNER_ORDER:ACCEPT:%'",Integer.class,next));
        assertEquals(cancel?0:1,db.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=3",Integer.class,next));
        assertEquals(0,metrics.get("accept.queue.depth").gauge().value());
        assertEquals(1,metrics.get("accept.permits.available").gauge().value());
    }
}
