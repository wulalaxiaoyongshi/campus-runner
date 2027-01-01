package com.campus.runner.modules.order.admission;

import com.alibaba.csp.sentinel.*;
import com.alibaba.csp.sentinel.slots.block.*;
import com.alibaba.csp.sentinel.slots.block.degrade.*;
import com.alibaba.csp.sentinel.slots.block.flow.*;
import com.alibaba.csp.sentinel.slots.block.flow.param.*;
import com.campus.runner.modules.order.controller.AppRunnerOrderController;
import com.campus.runner.common.result.Result;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;

final class AcceptTraffic implements HandlerInterceptor {
    static final String ROOT="campus.accept.", LOCK=ROOT+"lock", ACTOR=ROOT+"actor";
    private static final String HTTP=ROOT+"http";
    private final MeterRegistry metrics;
    private static final ObjectMapper JSON = new ObjectMapper();

    static boolean handles(Object handler) {
        return handler instanceof HandlerMethod h && AppRunnerOrderController.class.isAssignableFrom(h.getBeanType())
                && h.getMethod().getName().equals("acceptOrder");
    }

    static void reject(HttpServletResponse response, int code, String message) throws java.io.IOException {
        response.setContentType("application/json;charset=UTF-8");
        JSON.writeValue(response.getOutputStream(), Result.fail(code, message));
    }

    AcceptTraffic(AdmissionProperties p, MeterRegistry metrics) {
        this.metrics = metrics;
        // Sentinel managers are JVM-wide. Preserve rules belonging to other resources.
        var flows=new ArrayList<>(FlowRuleManager.getRules());
        flows.removeIf(r -> HTTP.equals(r.getResource()));
        if (p.getQps()>0) flows.add(flow(RuleConstant.FLOW_GRADE_QPS,p.getQps()));
        if (p.getInflight()>0) flows.add(flow(RuleConstant.FLOW_GRADE_THREAD,p.getInflight()));
        FlowRuleManager.loadRules(flows);
        var params=new ArrayList<>(ParamFlowRuleManager.getRules());
        params.removeIf(r -> ACTOR.equals(r.getResource()));
        if (p.getUserRate()>0) params.add(new ParamFlowRule(ACTOR).setParamIdx(0).setCount(p.getUserRate()));
        if (p.getOrderRate()>0) params.add(new ParamFlowRule(ACTOR).setParamIdx(1).setCount(p.getOrderRate()));
        ParamFlowRuleManager.loadRules(params);
        var breakers=new ArrayList<>(DegradeRuleManager.getRules());
        breakers.removeIf(r -> LOCK.equals(r.getResource()));
        if (p.isLock() && p.isBreaker()) {
            breakers.add(breaker(RuleConstant.DEGRADE_GRADE_EXCEPTION_RATIO,0.5));
            breakers.add(breaker(RuleConstant.DEGRADE_GRADE_RT,p.getSlowMs()).setSlowRatioThreshold(0.7));
        }
        DegradeRuleManager.loadRules(breakers);
    }

    private static DegradeRule breaker(int grade,double count) {
        return new DegradeRule(LOCK).setGrade(grade).setCount(count)
                .setMinRequestAmount(10).setStatIntervalMs(5000).setTimeWindow(3);
    }

    private static FlowRule flow(int grade,int count) {
        FlowRule rule = new FlowRule(HTTP);
        rule.setGrade(grade);
        rule.setCount(count);
        return rule;
    }

    @Override
    public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) throws Exception {
        if (!handles(handler)) return true;
        try {
            request.setAttribute(HTTP,SphU.entry(HTTP,EntryType.IN));
            return true;
        } catch (BlockException e) {
            boolean busy=e.getRule() instanceof FlowRule rule && rule.getGrade()==RuleConstant.FLOW_GRADE_THREAD;
            metrics.counter("accept.blocked","reason",busy?"inflight":"qps").increment();
            if (busy) reject(response,48003,"接单请求繁忙，请稍后再试");
            else reject(response,48002,"接单请求过于频繁，请稍后再试");
            return false;
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception ex) {
        if (request.getAttribute(HTTP) instanceof Entry entry) {
            request.removeAttribute(HTTP);
            entry.exit();
        }
    }
}
