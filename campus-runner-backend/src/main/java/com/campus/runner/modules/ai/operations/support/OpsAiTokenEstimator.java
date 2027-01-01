package com.campus.runner.modules.ai.operations.support;

import org.springframework.stereotype.Component;

/**
 * 当前 DeepSeekChatClient 未返回 usage 时的保守估算器。
 * 后续客户端返回真实 usage 后可直接替换实现。
 */
@Component
public class OpsAiTokenEstimator {

    public int estimate(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        return Math.max(1, (int) Math.ceil(text.length() / 4.0D));
    }
}
