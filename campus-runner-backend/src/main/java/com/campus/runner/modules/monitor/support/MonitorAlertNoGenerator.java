package com.campus.runner.modules.monitor.support;

import com.campus.runner.common.id.SnowflakeIdGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 监控告警编号生成器。
 *
 * 生成格式：
 * AL + 雪花ID
 *
 * 示例：
 * AL747329842018590720
 *
 * 为什么不直接暴露 SnowflakeIdGenerator：
 * 1. 雪花 ID 是通用 ID 生成能力。
 * 2. 告警编号是业务编号。
 * 3. 业务编号应该有自己的前缀、格式和语义。
 */
@Component
@RequiredArgsConstructor
public class MonitorAlertNoGenerator {

    private static final String ALERT_NO_PREFIX = "AL";

    private final SnowflakeIdGenerator snowflakeIdGenerator;

    /**
     * 生成告警编号。
     *
     * @return 告警编号
     */
    public String nextAlertNo() {
        return ALERT_NO_PREFIX
                + snowflakeIdGenerator.nextId();
    }
}