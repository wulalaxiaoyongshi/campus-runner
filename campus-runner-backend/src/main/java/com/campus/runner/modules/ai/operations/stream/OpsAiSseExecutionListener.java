package com.campus.runner.modules.ai.operations.stream;

import com.campus.runner.modules.ai.operations.model.OpsAiExecutionListener;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryPlan;
import com.campus.runner.modules.ai.support.OpsMetricQueryResult;

import java.util.Map;

/**
 * 将第三批查询编排事件桥接到第五批 SSE 发布器。
 *
 * <p>客户端断开后不再发送事件，但不强制中断已经开始的业务查询；
 * 查询会继续完成并落库，管理员可稍后通过结果详情接口读取。</p>
 */
public class OpsAiSseExecutionListener
        implements OpsAiExecutionListener {

    private final OpsAiStreamEventPublisher publisher;

    public OpsAiSseExecutionListener(
            OpsAiStreamEventPublisher publisher
    ) {
        this.publisher = publisher;
    }

    @Override
    public void onPlan(OpsAiQueryPlan plan) {
        if (connected()) {
            publisher.plan(plan);
        }
    }

    @Override
    public void onToolCall(
            Map<String, Object> toolCall
    ) {
        if (connected()) {
            publisher.toolCall(toolCall);
        }
    }

    @Override
    public void onData(
            OpsMetricQueryResult result
    ) {
        if (connected()) {
            publisher.data(result);
        }
    }

    @Override
    public void onAnalysisDelta(String text) {
        if (connected()) {
            publisher.analysisDelta(text);
        }
    }

    @Override
    public void onChart(
            Map<String, Object> chartSpec
    ) {
        if (connected()) {
            publisher.chart(chartSpec);
        }
    }

    private boolean connected() {
        return !publisher.isCancelled();
    }
}
