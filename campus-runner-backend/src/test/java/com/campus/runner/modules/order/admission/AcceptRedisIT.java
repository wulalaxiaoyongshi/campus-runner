package com.campus.runner.modules.order.admission;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.*;
import java.time.Duration;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.redisson.api.RLock;
import org.redisson.api.RFuture;
import org.redisson.api.RedissonClient;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit only. Run through Test-AdmissionRedis.ps1 after HTTP load has stopped. */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AcceptRedisIT {
    static final long ORDER = ThreadLocalRandom.current().nextLong(100000000000L, 900000000000L);
    static final String KEY="campus:accept:v1:"+ORDER;
    static final AdmissionProperties props=new AdmissionProperties();
    static final SimpleMeterRegistry metrics=new SimpleMeterRegistry();
    static RedissonClient client;
    static AcceptAdmission gate;

    static RedissonClient connect() { return connect(props); }

    static RedissonClient connect(AdmissionProperties settings) {
        var host=new RedisProperties();
        host.setHost("127.0.0.1");
        host.setPort(16381);
        host.setUsername("campus_perf");
        host.setPassword(java.util.Objects.requireNonNull(System.getenv("IT_REDIS")));
        var c=new AdmissionConfiguration().acceptRedis(host,settings);
        if (!c.getBucket("a0:identity").get().equals(System.getenv("IT_MARKER"))) {
            c.shutdown();
            throw new IllegalStateException("Independent Redis identity mismatch");
        }
        return c;
    }

    @BeforeAll static void setup() {
        props.setLock(true);
        props.setLeaseMs(2000);
        props.setTimeoutMs(650);
        props.setPermits(1);
        props.setSemaphore(true);
        client=connect();
        gate=new AcceptAdmission(props,client,metrics);
    }

    @BeforeEach void login(){ AcceptAdmissionTest.login(91); }
    @AfterEach void clear(){
        com.campus.runner.common.auth.LoginUserContext.clear();
        assertEquals(1,metrics.get("accept.permits.available").gauge().value());
    }
    @AfterAll static void finish(){ if(client!=null)client.shutdown(); }

    @Test @Order(1) void nonblockingAndRollback(){
        var lock=client.getLock(KEY);
        assertTrue(lock.tryLockAsync(0,10000,TimeUnit.MILLISECONDS,Long.MAX_VALUE).toCompletableFuture().join());
        try {
            assertEquals(48001,gate.execute(ORDER,()->fail()).getCode());
        } finally { lock.unlockAsync(Long.MAX_VALUE).toCompletableFuture().join(); }
        assertThrows(IllegalStateException.class,()->gate.execute(ORDER,()->{
            assertEquals(48003,gate.execute(ORDER+1,()->fail()).getCode());
            assertFalse(client.getLock(KEY.replace(""+ORDER,""+(ORDER+1))).isLocked());
            throw new IllegalStateException("rollback");
        }));
        assertFalse(lock.isLocked());
        assertEquals(200,gate.execute(ORDER,()->1).getCode());
    }

    @Test @Order(2) void expiredOwnerCannotUnlockNewOwnerOrChangeSuccess(){
        RLock other=client.getLock(KEY);
        var result=gate.execute(ORDER,()->{
            try {
                assertTrue(other.tryLock(5,10,TimeUnit.SECONDS));
                return 42;
            } catch(InterruptedException e){throw new AssertionError(e);}
        });
        try {
            assertEquals(42,result.getData());
            assertTrue(other.isHeldByCurrentThread());
            assertEquals(1,metrics.counter("accept.unlock.failed").count());
        } finally {other.unlock();}
    }

    @Test @Order(3) void processDeath() throws Exception {
        var child=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),
              "-Xmx96m","-cp",System.getProperty("java.class.path"),AcceptRedisIT.class.getName(),KEY)
              .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try {
            assertTrue(child.waitFor(30,TimeUnit.SECONDS));
            assertEquals(0,child.exitValue());
            assertTrue(client.getLock(KEY).isLocked());
            var next=client.getLock(KEY);
            assertTrue(next.tryLock(8,4,TimeUnit.SECONDS));
            next.unlock();
        } finally { if(child.isAlive())child.destroyForcibly(); }
    }

    public static void main(String[] args) throws Exception {
        var c=connect();
        if(!c.getLock(args[0]).tryLock(0,4,TimeUnit.SECONDS))throw new IllegalStateException();
        Runtime.getRuntime().halt(0);
    }

    @Test @Order(4) void ambiguousReply() {
        // Real Redis mutation; test proxy loses only the acknowledgement.
        RLock delegate=client.getLock(KEY);
        RFuture<Boolean> lostResponse=org.mockito.Mockito.mock(RFuture.class);
        org.mockito.Mockito.when(lostResponse.toCompletableFuture()).thenReturn(new CompletableFuture<>());
        RLock uncertain=org.mockito.Mockito.mock(RLock.class);
        RedissonClient edge=org.mockito.Mockito.mock(RedissonClient.class);
        org.mockito.Mockito.when(edge.getLock(KEY)).thenReturn(uncertain);
        org.mockito.Mockito.when(uncertain.tryLockAsync(org.mockito.ArgumentMatchers.eq(0L),
            org.mockito.ArgumentMatchers.eq(2000L),org.mockito.ArgumentMatchers.eq(TimeUnit.MILLISECONDS),
            org.mockito.ArgumentMatchers.anyLong())).thenAnswer(call->{
                assertTrue(delegate.tryLockAsync(0,2000,TimeUnit.MILLISECONDS,(long)call.getArgument(3))
                        .toCompletableFuture().get(2,TimeUnit.SECONDS));
                return lostResponse;
            });
        var lost=new AcceptAdmission(props,edge,new SimpleMeterRegistry());
        assertEquals(48004,lost.execute(ORDER,()->fail()).getCode());
        assertTrue(delegate.isLocked());
        assertTimeoutPreemptively(Duration.ofSeconds(6),()->{
            assertTrue(delegate.tryLock(4,3,TimeUnit.SECONDS));
            delegate.unlock();
        });
    }

    @Test @Order(5) void deadlineAndLeaseVariants() throws Exception {
        for (int[] settings : new int[][]{{300,15000},{600,30000}}) {
            var p = new AdmissionProperties();
            p.setLock(true);
            p.setTimeoutMs(settings[0]);
            p.setLeaseMs(settings[1]);
            var variant = connect(p);
            var registry = new SimpleMeterRegistry();
            try {
                var isolated = new AcceptAdmission(p,variant,registry);
                long start = System.nanoTime();
                assertEquals(200,isolated.execute(ORDER,()->{
                    long ttl = variant.getLock(KEY).remainTimeToLive();
                    assertTrue(ttl>0 && ttl<=settings[1]);
                    System.out.printf("deadlineMs=%d leaseMs=%d observedTTL=%d%n",settings[0],settings[1],ttl);
                    return 42;
                }).getCode());
                assertFalse(client.getLock(KEY).isLocked());
                System.out.printf("lockTTLUnlockAndCheckMs=%d%n",TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
            } finally {
                variant.shutdown();
                registry.close();
            }
        }
    }

    @Test @Order(6) void redisRestartAndRecovery() throws Exception {
        Path dir=Path.of(System.getenv("IT_DIR"));
        Files.createFile(dir.resolve("stop-request"));
        try {
            await(dir.resolve("offline"));
            long start=System.nanoTime();
            assertEquals(48004,gate.execute(ORDER,()->fail()).getCode());
            assertTrue(System.nanoTime()-start<TimeUnit.SECONDS.toNanos(3));
            var p=new AdmissionProperties();
            p.setLock(true);
            p.setSemaphore(true);
            p.setMaxWaiters(92);
            p.setWaitMs(8000);
            var m=new SimpleMeterRegistry();
            try {
                assertEquals(48004,new AcceptAdmission(p,client,m).execute(ORDER,()->fail("Q13")).getCode());
                assertEquals(8,m.get("accept.permits.available").gauge().value());
                assertEquals(0,m.get("accept.queue.depth").gauge().value());
            } finally {m.close();}
        } finally { Files.createFile(dir.resolve("resume-request")); }
        await(dir.resolve("online"));
        long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(20);
        while(System.nanoTime()<until) {
            try { if(client.getBucket("a0:identity").get().equals(System.getenv("IT_MARKER")))break; }
            catch(RuntimeException ignored){Thread.sleep(200);}
        }
        assertEquals(200,gate.execute(ORDER,()->1).getCode());
        assertFalse(client.getLock(KEY).isLocked());
    }

    @Test @Order(7) void q08ExpiredWaiterAndQ10SameOrder() throws Exception {
        var p=new AdmissionProperties();
        p.setLock(true);
        p.setSemaphore(true);
        p.setPermits(1);
        p.setWaitMs(6000);
        p.setMaxWaiters(1);
        var m=new SimpleMeterRegistry();
        var queue=new AcceptAdmission(p,client,m);
        RLock replacement=client.getLock(KEY);
        var started=new CountDownLatch(1);
        var finish=new CountDownLatch(1);
        try (var workers=Executors.newFixedThreadPool(2)) {
            var first=workers.submit(()->{
                AcceptAdmissionTest.login(88);
                try {
                    return queue.execute(ORDER+1,()->{
                        started.countDown();
                        try {assertTrue(finish.await(8,TimeUnit.SECONDS));}
                        catch(InterruptedException e){throw new AssertionError(e);}
                        return 1;
                    }).getCode();
                } finally {com.campus.runner.common.auth.LoginUserContext.clear();}
            });
            try {
                assertTrue(started.await(3,TimeUnit.SECONDS));
                var waiting=workers.submit(()->{
                    AcceptAdmissionTest.login(89);
                    try {return queue.execute(ORDER,()->fail("stale owner entered")).getCode();}
                    finally {com.campus.runner.common.auth.LoginUserContext.clear();}
                });
                long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
                var depth=m.get("accept.queue.depth").gauge();
                while(depth.value()==0 && System.nanoTime()<until)Thread.sleep(5);
                assertEquals(1,depth.value());
                assertEquals(48001,queue.execute(ORDER,()->fail()).getCode());
                assertEquals(48007,queue.execute(ORDER+2,()->fail()).getCode());
                assertFalse(client.getLock("campus:accept:v1:"+(ORDER+2)).isLocked());
                // Expire only this synthetic key while the first order still occupies the permit.
                assertTrue(client.getBucket(KEY).expire(Duration.ofMillis(60)));
                assertTrue(replacement.tryLock(3,10,TimeUnit.SECONDS));
                finish.countDown();
                assertEquals(200,first.get(2,TimeUnit.SECONDS));
                assertEquals(48001,waiting.get(2,TimeUnit.SECONDS));
                assertEquals(1,m.get("accept.blocked").tag("reason","lostLease").counter().count());
                assertTrue(replacement.isHeldByCurrentThread());
                assertEquals(0,depth.value());
                assertEquals(1,m.get("accept.permits.available").gauge().value());
            } finally {
                finish.countDown();
                if(replacement.isHeldByCurrentThread())replacement.unlock();
            }
            assertEquals(200,queue.execute(ORDER,()->42).getCode());
            assertFalse(replacement.isLocked());
        } finally {m.close();}
    }

    private void await(Path flag) throws Exception {
        for(int n=0;n<600;n++){
            if(Files.exists(flag))return;
            Thread.sleep(100);
        }
        fail("Missing signal "+flag.getFileName());
    }
}