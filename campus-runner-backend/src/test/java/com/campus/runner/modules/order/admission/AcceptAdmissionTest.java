package com.campus.runner.modules.order.admission;

import com.campus.runner.common.auth.*;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.order.controller.AppRunnerOrderController;
import com.campus.runner.modules.order.dto.RunnerOrderActionDTO;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.method.HandlerMethod;

import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

class AcceptAdmissionTest {
    private final SimpleMeterRegistry meter = new SimpleMeterRegistry();
    private final AdmissionProperties p = new AdmissionProperties();

    static void login(long uid) {
        LoginUserContext.set(LoginUser.builder().userId(uid).userType(LoginUserTypeEnum.APP_USER.getCode()).build());
    }

    @AfterEach void clear() { LoginUserContext.clear(); meter.close(); }

    @Test void switchesOffDelegateOnce() {
        var gate=new AcceptAdmission(p,null,meter);
        assertEquals("ok",gate.execute(12,()->"ok").getData());
    }

    @Test void sessionOutageMappingIsScopedToProtectedAccept() throws Exception {
        var resolvers = new java.util.ArrayList<org.springframework.web.servlet.HandlerExceptionResolver>();
        var config = new AdmissionConfiguration();
        config.acceptLimits(p,meter).extendHandlerExceptionResolvers(resolvers);
        assertTrue(resolvers.isEmpty());
        p.setSemaphore(true);
        config.acceptLimits(p,meter).extendHandlerExceptionResolvers(resolvers);
        var controller = new AppRunnerOrderController(null,new AcceptAdmission(p,null,meter));
        var accept = new HandlerMethod(controller,"acceptOrder",Long.class,RunnerOrderActionDTO.class);
        var other = new HandlerMethod(controller,"startDelivery",Long.class,RunnerOrderActionDTO.class);
        var outage = new org.springframework.data.redis.RedisConnectionFailureException("test");
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var resolver = resolvers.getFirst();
        assertNull(resolver.resolveException(request,response,other,outage));
        assertNull(resolver.resolveException(request,response,accept,new IllegalStateException()));
        assertNotNull(resolver.resolveException(request,response,accept,outage));
        assertTrue(response.getContentAsString().contains("48006"));
    }

    @Test void noIdentityCannotEnter() {
        p.setSemaphore(true);
        var gate=new AcceptAdmission(p,null,meter);
        assertThrows(BusinessException.class,()->gate.execute(1,()->fail()));
    }

    @Test void capacityReleasedOnlyByHolder() throws Exception {
        p.setSemaphore(true);
        p.setPermits(1);
        var gate=new AcceptAdmission(p,null,meter);
        var entered=new CountDownLatch(1);
        var leave=new CountDownLatch(1);
        login(2);
        try (var executor=Executors.newSingleThreadExecutor()) {
            var f=executor.submit(()->{
                login(1);
                try {
                    return gate.execute(1,()->{
                        entered.countDown();
                        try { assertTrue(leave.await(5,TimeUnit.SECONDS)); }
                        catch(InterruptedException e){throw new AssertionError(e);}
                        throw new IllegalStateException("rollback");
                    });
                } finally { LoginUserContext.clear(); }
            });
            try {
                assertTrue(entered.await(5,TimeUnit.SECONDS));
                for(int i=0;i<3;i++) assertEquals(48003,gate.execute(2,()->fail()).getCode());
            } finally {leave.countDown();}
            assertInstanceOf(IllegalStateException.class,assertThrows(ExecutionException.class,
                    ()->f.get(5,TimeUnit.SECONDS)).getCause());
        }
        assertEquals(48005,gate.execute(2,()->{throw new TransactionSystemException("commit unknown");}).getCode());
        assertEquals(200,gate.execute(2,()->"ok").getCode());
        assertEquals(1,meter.get("accept.permits.available").gauge().value());
    }

    @Test void actorAndOptionalOrderLimitsAreIndependent() {
        p.setSentinel(true);
        p.setOrderRate(1);
        p.setUserRate(1);
        new AcceptTraffic(p,meter);
        var gate=new AcceptAdmission(p,null,meter);
        login(41);
        assertEquals(200,gate.execute(123,()->1).getCode());
        assertEquals(48002,gate.execute(124,()->fail()).getCode());
        login(42);
        assertEquals(48002,gate.execute(123,()->fail()).getCode());
        login(43);
        assertEquals(200,gate.execute(125,()->1).getCode());
    }

    @Test void explicitFailureTripsOnlyTheLockCircuit() {
        p.setSentinel(true);
        p.setLock(true);
        p.setUserRate(0);
        var redis=org.mockito.Mockito.mock(org.redisson.api.RedissonClient.class);
        org.mockito.Mockito.when(redis.getLock(org.mockito.ArgumentMatchers.anyString()))
                .thenThrow(new org.redisson.client.RedisException("injected"));
        new AcceptTraffic(p,meter);
        var gate=new AcceptAdmission(p,redis,meter);
        login(226);
        for (int i=0;i<13;i++) assertEquals(48004,gate.execute(900+i,()->fail()).getCode());
        assertTrue(meter.get("accept.blocked").tag("reason","circuit").counter().count()>0);
    }

    @Test void entryQpsUsesOneStableResourceAcrossOrders() throws Exception {
        p.setSentinel(true);
        p.setQps(1);
        p.setInflight(0);
        var traffic=new AcceptTraffic(p,meter);
        var controller=new AppRunnerOrderController(null,new AcceptAdmission(p,null,meter));
        var handler=new HandlerMethod(controller,"acceptOrder",Long.class,RunnerOrderActionDTO.class);
        int passed=0;
        for(int n=0;n<4;n++){
            var request=new MockHttpServletRequest("POST","/app-api/v1/runner/orders/"+n+"/accept");
            var response=new MockHttpServletResponse();
            if(traffic.preHandle(request,response,handler)){
                passed++;
                traffic.afterCompletion(request,response,handler,null);
            }else assertTrue(response.getContentAsString().contains("48002"));
        }
        // Statistics persist across rule reloads in the same Sentinel JVM.
        assertTrue(passed<=1);
    }

    @Test void inflightRejectsBeforeControllerAndReleases() throws Exception {
        p.setSentinel(true);
        p.setInflight(1);
        var traffic=new AcceptTraffic(p,meter);
        var controller=new AppRunnerOrderController(null,new AcceptAdmission(p,null,meter));
        var handler=new HandlerMethod(controller,"acceptOrder",Long.class,RunnerOrderActionDTO.class);
        var first=new MockHttpServletRequest();
        var response=new MockHttpServletResponse();
        assertTrue(traffic.preHandle(first,response,handler));
        try {
            assertFalse(traffic.preHandle(new MockHttpServletRequest(),response,handler));
            assertTrue(response.getContentAsString().contains("48003"));
        } finally {traffic.afterCompletion(first,response,handler,null);}
        assertTrue(traffic.preHandle(first,response,handler));
        traffic.afterCompletion(first,response,handler,null);
    }
}
