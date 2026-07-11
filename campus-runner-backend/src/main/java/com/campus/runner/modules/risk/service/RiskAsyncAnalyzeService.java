package com.campus.runner.modules.risk.service;

import com.campus.runner.modules.risk.mq.message.RiskAnalyzeMessage;

/**
 * P09 风控异步分析 Service。
 *
 * 后续第 8 批会由 MQ Consumer 调用。
 */
public interface RiskAsyncAnalyzeService {

    /**
     * 执行异步风控分析。
     */
    void analyze(
            RiskAnalyzeMessage message
    );
}