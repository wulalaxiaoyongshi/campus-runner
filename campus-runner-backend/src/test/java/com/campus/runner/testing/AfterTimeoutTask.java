package com.campus.runner.testing;

import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskCreateResultVO;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import java.util.function.Consumer;
import java.util.function.Supplier;

@Aspect
class AfterTimeoutTask {
    private final ThreadLocal<Consumer<OrderTimeoutTaskCreateResultVO>> hook = new ThreadLocal<>();
    <T> T during(Consumer<OrderTimeoutTaskCreateResultVO> action, Supplier<T> request) {
        hook.set(action);
        try { return request.get(); } finally { hook.remove(); }
    }
    @AfterReturning(pointcut="execution(* com.campus.runner.modules.timeout.service.OrderTimeoutTaskCreateService+.createWaitPayTimeoutTask(..))", returning="result")
    public void after(OrderTimeoutTaskCreateResultVO result) {
        var action=hook.get();
        if(action!=null) action.accept(result);
    }
}
