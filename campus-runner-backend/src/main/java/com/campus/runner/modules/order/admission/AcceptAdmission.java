package com.campus.runner.modules.order.admission;

import com.alibaba.csp.sentinel.*;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.campus.runner.common.auth.LoginUserContext;
import com.campus.runner.common.result.Result;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.TransactionSystemException;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/** HTTP facade only. The supplied operation must call the existing transactional proxy. */
@Slf4j
public final class AcceptAdmission {
    private final AdmissionProperties p;
    private final RedissonClient redis;
    private final Semaphore permits;
    private final MeterRegistry metrics;
    private final Semaphore slots;
    private final io.micrometer.core.instrument.Timer waitTime;
    // Never reuse a servlet thread's ownership after a lost reply or failed unlock.
    private static final AtomicLong OWNER = new AtomicLong();

    AcceptAdmission(AdmissionProperties p, RedissonClient redis, MeterRegistry metrics) {
        this.p=p;
        this.redis=redis;
        this.metrics=metrics;
        permits=new Semaphore(p.getPermits(), p.getMaxWaiters() > 0);
        slots=new Semaphore(p.getMaxWaiters());
        waitTime=metrics.timer("accept.queue.wait");
        metrics.gauge("accept.queue.depth",slots,s -> p.getMaxWaiters()-s.availablePermits());
        metrics.gauge("accept.permits.available",permits,Semaphore::availablePermits);
    }

    public <T> Result<T> execute(long orderId, Supplier<T> transaction) {
        if (!p.isSentinel() && !p.isLock() && !p.isSemaphore()) return Result.success(transaction.get());
        if (TransactionSynchronizationManager.isActualTransactionActive())
            throw new IllegalStateException("Admission must precede transaction start");
        Object[] args={LoginUserContext.getCurrentAppUserId(),orderId};
        Entry actor=null;
        try {
            if (p.isSentinel()) actor=SphU.entry(AcceptTraffic.ACTOR,EntryType.IN,1,args);
            return compete(orderId,transaction);
        } catch (BlockException e) {
            metrics.counter("accept.blocked","reason","parameter").increment();
            return Result.fail(48002,"接单请求过于频繁，请稍后再试");
        } finally {
            if (actor!=null) actor.exit(1,args);
        }
    }

    private <T> Result<T> compete(long orderId,Supplier<T> transaction) {
        long started=System.nanoTime();
        long owner=OWNER.incrementAndGet();
        RLock held=null;
        if (p.isLock()) {
            Entry probe=null;
            try {
                if (p.isSentinel() && p.isBreaker()) probe=SphU.entry(AcceptTraffic.LOCK);
                RLock lock=redis.getLock("campus:accept:v1:"+orderId);
                if (!lock.tryLockAsync(0,p.getLeaseMs(),TimeUnit.MILLISECONDS,owner)
                        .toCompletableFuture().get(p.getTimeoutMs(),TimeUnit.MILLISECONDS)) {
                    metrics.counter("accept.blocked","reason","competing").increment();
                    return Result.fail(48001,"订单竞争中，请稍后刷新");
                }
                held=lock;
            } catch (Exception e) {
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                if (probe!=null) Tracer.traceEntry(e,probe);
                metrics.counter("accept.blocked","reason",e instanceof BlockException?"circuit":"redis").increment();
                // An unknown acquire may have taken effect. The explicit finite lease bounds it.
                return Result.fail(48004,"接单服务暂时不可用，请稍后再试");
            } finally {
                if (probe!=null) probe.exit();
            }
        }
        try {
            boolean acquired=false;
            boolean waited=false;
            try {
                if (p.isSemaphore()) {
                    if (p.getMaxWaiters()==0) {
                        acquired=permits.tryAcquire();
                        if (!acquired) return blocked("permits",48003,"接单交易繁忙，请稍后再试");
                    } else {
                        // Unlike untimed tryAcquire(), the zero-time probe respects FIFO.
                        acquired=permits.tryAcquire(0,TimeUnit.MILLISECONDS);
                        if (!acquired) {
                            if (!slots.tryAcquire()) return blocked("queueFull",48007,"接单等待人数已满，请稍后再试");
                            waited=true;
                            long since=System.nanoTime();
                            int depth=p.getMaxWaiters()-slots.availablePermits();
                            try {
                                acquired=permits.tryAcquire(p.getWaitMs(),TimeUnit.MILLISECONDS);
                            } finally {
                                slots.release();
                                long elapsed=System.nanoTime()-since;
                                waitTime.record(elapsed,TimeUnit.NANOSECONDS);
                                log.debug("acceptQueue order={} depth={} nanos={} acquired={}",orderId,depth,elapsed,acquired);
                            }
                            if (!acquired) return blocked("waitTimeout",48008,"等待接单许可超时，请稍后再试");
                        }
                        if (waited && held!=null) {
                            Boolean valid=stillHeld(held,owner);
                            if (valid==null) return Result.fail(48004,"接单服务暂时不可用，请稍后再试");
                            if (!valid || System.nanoTime()-started >= TimeUnit.MILLISECONDS.toNanos(p.getLeaseMs()-p.getTimeoutMs()))
                                return blocked("lostLease",48001,"订单竞争资格已过期，请稍后刷新");
                        }
                        if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                    }
                }
                return Result.success(transaction.get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return blocked("interrupted",48009,"接单等待已中断，请刷新订单");
            } catch (TransactionSystemException e) {
                metrics.counter("accept.transaction.unknown").increment();
                log.error("Unknown accept outcome for order {}",orderId,e);
                return Result.fail(48005,"接单结果待确认，请使用原请求号查询或重试");
            } finally {
                if (acquired) permits.release();
            }
        } finally {
            if (held!=null) {
                // Perform bounded owner-specific cleanup even on an interrupted servlet thread.
                boolean interrupted=Thread.interrupted();
                try { release(held,owner); }
                finally { if (interrupted) Thread.currentThread().interrupt(); }
            }
        }
    }

    private <T> Result<T> blocked(String reason,int code,String message) {
        metrics.counter("accept.blocked","reason",reason).increment();
        return Result.fail(code,message);
    }

    // A different owner may have acquired this order during the wait. Never renew or steal it.
    private Boolean stillHeld(RLock lock,long owner) throws InterruptedException {
        Entry probe=null;
        try {
            if (p.isSentinel() && p.isBreaker()) probe=SphU.entry(AcceptTraffic.LOCK);
            return lock.isHeldByThreadAsync(owner).toCompletableFuture().get(p.getTimeoutMs(),TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            throw e;
        } catch (Exception e) {
            if (probe!=null) Tracer.traceEntry(e,probe);
            metrics.counter("accept.blocked","reason",e instanceof BlockException?"circuit":"redisRecheck").increment();
            return null;
        } finally {
            if (probe!=null) probe.exit();
        }
    }

    private void release(RLock lock,long owner) {
        try {
            lock.unlockAsync(owner).toCompletableFuture().get(p.getTimeoutMs(),TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            metrics.counter("accept.unlock.failed").increment();
            log.warn("Accept lease release failed, relying on TTL: {} ({})",lock.getName(),e.getClass().getSimpleName());
        }
    }
}
