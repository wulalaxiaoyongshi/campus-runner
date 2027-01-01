package com.campus.runner.modules.ai.operations.stream;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 当前节点上的活动 SSE 连接注册表。
 *
 * <p>多实例部署时，它只负责本节点连接；查询幂等与处理租约仍由 MySQL 保证。</p>
 */
@Component
public class OpsAiStreamRegistry {

    private final Map<String, OpsAiStreamHandle> handles =
            new ConcurrentHashMap<>();

    public boolean register(OpsAiStreamHandle handle) {
        return handles.putIfAbsent(handle.getStreamKey(), handle) == null;
    }

    public OpsAiStreamHandle get(String streamKey) {
        return handles.get(streamKey);
    }

    public void remove(String streamKey, OpsAiStreamHandle expected) {
        handles.remove(streamKey, expected);
    }

    public int activeCount() {
        return handles.size();
    }
}
