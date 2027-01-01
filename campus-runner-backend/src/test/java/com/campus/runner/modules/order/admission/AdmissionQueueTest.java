package com.campus.runner.modules.order.admission;

import com.campus.runner.common.auth.LoginUserContext;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static java.util.concurrent.TimeUnit.*;
import static org.junit.jupiter.api.Assertions.*;

class AdmissionQueueTest {
    private final SimpleMeterRegistry meter=new SimpleMeterRegistry();
    private final AdmissionProperties settings=new AdmissionProperties();
    private final ExecutorService workers=Executors.newFixedThreadPool(3);
    private final CountDownLatch leave=new CountDownLatch(1);
    private Future<Integer> first;
    private AcceptAdmission gate;

    @BeforeEach void setup() {
        AcceptAdmissionTest.login(11);
        settings.setSemaphore(true);
        settings.setPermits(1);
        settings.setMaxWaiters(1);
        settings.setWaitMs(4000);
    }

    private void occupy() throws Exception {
        gate=new AcceptAdmission(settings,null,meter);
        var started=new CountDownLatch(1);
        first=workers.submit(()->{
            AcceptAdmissionTest.login(12);
            try {
                return gate.execute(10,()->{
                    started.countDown();
                    try {assertTrue(leave.await(7,SECONDS));}
                    catch(InterruptedException e){throw new AssertionError(e);}
                    return 1;
                }).getCode();
            } finally {LoginUserContext.clear();}
        });
        assertTrue(started.await(3,SECONDS));
    }

    private Future<Integer> enqueue(AtomicReference<Thread> thread) throws Exception {
        var f=workers.submit(()->{
            AcceptAdmissionTest.login(13);
            thread.set(Thread.currentThread());
            try {
                int code=gate.execute(11,()->2).getCode();
                if (code==48009) assertTrue(Thread.currentThread().isInterrupted());
                return code;
            } finally {LoginUserContext.clear();}
        });
        long until=System.nanoTime()+SECONDS.toNanos(2);
        while(depth()==0 && System.nanoTime()<until) MILLISECONDS.sleep(2);
        assertEquals(1,depth());
        assertFalse(f.isDone());
        return f;
    }

    private double depth(){return meter.get("accept.queue.depth").gauge().value();}

    @AfterEach void finish() throws Exception {
        leave.countDown();
        workers.shutdown();
        LoginUserContext.clear();
        try {
            assertTrue(workers.awaitTermination(8,SECONDS));
            if(first!=null)assertEquals(200,first.get());
            assertEquals(1,meter.get("accept.permits.available").gauge().value());
            assertEquals(0,depth());
        } finally { workers.shutdownNow();meter.close(); }
    }

    @Test void q01Free() {
        gate=new AcceptAdmission(settings,null,meter);
        assertEquals(11,gate.execute(10,()->11).getData());
        assertEquals(0,meter.get("accept.queue.wait").timer().count());
    }

    @Test void q02WaitAndQ03Transfer() throws Exception {
        occupy();
        var second=enqueue(new AtomicReference<>());
        leave.countDown();
        assertEquals(200,second.get(3,SECONDS));
        assertEquals(1,meter.get("accept.queue.wait").timer().count());
    }

    @Test void q04Full() throws Exception {
        occupy();
        var second=enqueue(new AtomicReference<>());
        assertEquals(48007,gate.execute(12,()->fail()).getCode());
        assertEquals(1,depth());
        leave.countDown();
        assertEquals(200,second.get(3,SECONDS));
    }

    @Test void q05Timeout() throws Exception {
        settings.setWaitMs(120);
        occupy();
        long start=System.nanoTime();
        assertEquals(48008,gate.execute(11,()->fail()).getCode());
        assertTrue(System.nanoTime()-start>=MILLISECONDS.toNanos(110));
        assertEquals(0,depth());
        assertEquals(0,meter.get("accept.permits.available").gauge().value());
    }

    @Test void q06Interrupted() throws Exception {
        occupy();
        AtomicReference<Thread> worker=new AtomicReference<>();
        var second=enqueue(worker);
        worker.get().interrupt();
        assertEquals(48009,second.get(2,SECONDS));
        assertEquals(0,depth());
        assertEquals(0,meter.get("accept.permits.available").gauge().value());
    }

    @Test void q14ExceptionsAndPartialConfiguration() {
        gate=new AcceptAdmission(settings,null,meter);
        for(int i=0;i<4;i++) {
            assertThrows(IllegalArgumentException.class,()->gate.execute(1,()->{throw new IllegalArgumentException();}));
            assertEquals(200,gate.execute(1,()->42).getCode());
        }
        var invalid=new AdmissionProperties();
        invalid.setWaitMs(5000);
        assertFalse(invalid.isWaitSafe());
        invalid.setMaxWaiters(92);
        invalid.setSemaphore(true);
        invalid.setLock(true);
        invalid.setLeaseMs(6000);
        assertFalse(invalid.isWaitSafe());
    }

    @Test void q15Legacy() throws Exception {
        settings.setMaxWaiters(0);
        settings.setWaitMs(0);
        occupy();
        assertEquals(48003,gate.execute(11,()->fail()).getCode());
        assertEquals(0,meter.get("accept.queue.wait").timer().count());
    }
}
