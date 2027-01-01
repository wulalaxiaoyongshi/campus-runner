package com.campus.runner.testing;

import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.timeout.mq.OrderTimeoutRocketMqConsumer;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.env.MapPropertySource;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class TimeoutRestartIntegrationTest {
    private AnnotationConfigApplicationContext start(){
        var app=new AnnotationConfigApplicationContext();
        app.getEnvironment().setActiveProfiles("test");
        app.getEnvironment().getPropertySources().addFirst(new MapPropertySource("pf07",Map.of("transaction-test.maximum-pool-size",4)));
        app.registerBean(EtaCacheService.class,()->mock(EtaCacheService.class));
        app.registerBean(DispatchCacheService.class,()->mock(DispatchCacheService.class));
        app.register(IntegrationTestBase.TestConfig.class,OrderIdempotencyIntegrationTest.Config.class,
                PaymentTimeoutRaceIntegrationTest.Config.class);
        app.refresh();
        return app;
    }
    private PaymentTimeoutRaceIntegrationTest harness(AnnotationConfigApplicationContext app){
        var test=new PaymentTimeoutRaceIntegrationTest();
        app.getAutowireCapableBeanFactory().autowireBean(test);
        return test;
    }
    @Test void pf07() throws Exception {
        long event,order;
        HikariDataSource oldPool;
        try(var first=start()){
            var h=harness(first);var f=h.pending();
            var original=h.original(f);h.early(f,original);
            event=h.event(f);order=f.order();
            h.advance(f);
            oldPool=first.getBean(HikariDataSource.class);
            assertTrue(h.transport.deliveries.isEmpty());
        }
        assertTrue(oldPool.isClosed());
        try(var second=start()){
            var h=harness(second);
            assertTrue(h.transport.deliveries.isEmpty());
            h.scan(event);
            var recovered=h.transport.deliveries.remove();
            new OrderTimeoutRocketMqConsumer(h.consumer).onMessage(recovered);
            assertEquals(10,h.db.queryForObject("SELECT order_status FROM campus_order WHERE id=?",Integer.class,order));
            assertEquals(1,h.db.queryForObject("SELECT COUNT(*) FROM order_status_log WHERE order_id=? AND event_type=11",Integer.class,order));
            h.scan(event);assertTrue(h.transport.deliveries.isEmpty());
            System.out.printf("RESTART order=%d event=%d oldPoolClosed=true newScanDelivered=true closeLogs=1%n",order,event);
        }
    }
    @Test void ob04RestartAfterSendFailure() throws Exception {
        long event;
        PaymentTimeoutRaceIntegrationTest.Fixture fixture;
        HikariDataSource oldPool;
        try(var first=start()) {
            var h=harness(first);
            fixture=h.pending();
            event=h.event(fixture);
            h.due(fixture);
            h.transport.failNext=true;
            h.scan(event);
            assertEquals(2,h.eventStatus(event));
            assertTrue(h.transport.deliveries.isEmpty());
            assertEquals(1,h.db.update("UPDATE outbox_event SET next_retry_time=NOW(3)-INTERVAL 1 SECOND WHERE id=? AND event_status=2",event));
            oldPool=first.getBean(HikariDataSource.class);
        }
        assertTrue(oldPool.isClosed());
        try(var second=start()) {
            var h=harness(second);
            assertTrue(h.transport.sends.isEmpty());
            h.scan(event);
            assertEquals(1,h.eventStatus(event));
            var message=h.transport.deliveries.remove();
            assertEquals(fixture.keys(),message.getKeys());
            new OrderTimeoutRocketMqConsumer(h.consumer).onMessage(message);
            h.terminal(fixture,h.state(h.db,fixture,"ob04Restart"),false,1);
            System.out.printf("OB_RESTART event=%d oldPoolClosed=true failedBeforeRestart=true sameKey=true%n",event);
        }
    }
}
