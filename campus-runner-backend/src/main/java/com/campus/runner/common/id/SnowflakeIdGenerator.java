package com.campus.runner.common.id;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 雪花算法 ID 生成器。
 *
 * 作用：
 * 1. 在 Java 服务内部生成全局唯一 Long ID。
 * 2. 不依赖数据库自增 ID。
 * 3. 适合生成订单号、支付号、告警编号、消息编号等业务编号。
 *
 * 雪花 ID 结构：
 *
 * 0 | 41位时间戳 | 5位数据中心ID | 5位机器ID | 12位序列号
 *
 * 位数说明：
 * 1. 最高位固定为 0，保证生成正数。
 * 2. 41 位时间戳可以支持约 69 年。
 * 3. 5 位 datacenterId 支持 0～31。
 * 4. 5 位 workerId 支持 0～31。
 * 5. 12 位 sequence 支持同一毫秒内 0～4095。
 *
 * 企业级注意：
 * 1. 多实例部署时，workerId 不能重复。
 * 2. 服务器时间不能频繁回拨。
 * 3. 如果发生小幅时钟回拨，等待到上次时间后继续生成。
 * 4. 如果发生大幅时钟回拨，直接抛异常，避免生成重复 ID。
 */
@Component
public class SnowflakeIdGenerator {

    /**
     * 自定义起始时间戳。
     *
     * 这里使用 2026-01-01 00:00:00 UTC。
     *
     * 为什么不用 1970：
     * 1. 时间戳差值更小；
     * 2. 生成的 ID 更短；
     * 3. 41 位时间可以从 2026 年继续使用约 69 年。
     */
    private static final long EPOCH = 1767225600000L;

    /**
     * 数据中心 ID 位数。
     */
    private static final long DATACENTER_ID_BITS = 5L;

    /**
     * 机器 ID 位数。
     */
    private static final long WORKER_ID_BITS = 5L;

    /**
     * 同一毫秒内序列号位数。
     */
    private static final long SEQUENCE_BITS = 12L;

    /**
     * 最大数据中心 ID：31。
     */
    private static final long MAX_DATACENTER_ID =
            ~(-1L << DATACENTER_ID_BITS);

    /**
     * 最大机器 ID：31。
     */
    private static final long MAX_WORKER_ID =
            ~(-1L << WORKER_ID_BITS);

    /**
     * 序列号掩码：4095。
     */
    private static final long SEQUENCE_MASK =
            ~(-1L << SEQUENCE_BITS);

    /**
     * 机器 ID 左移 12 位。
     */
    private static final long WORKER_ID_SHIFT =
            SEQUENCE_BITS;

    /**
     * 数据中心 ID 左移 17 位。
     */
    private static final long DATACENTER_ID_SHIFT =
            SEQUENCE_BITS + WORKER_ID_BITS;

    /**
     * 时间戳左移 22 位。
     */
    private static final long TIMESTAMP_LEFT_SHIFT =
            SEQUENCE_BITS + WORKER_ID_BITS + DATACENTER_ID_BITS;

    /**
     * 允许的小幅时钟回拨毫秒数。
     *
     * 如果当前时间比上一次生成 ID 的时间小于等于 5ms，
     * 可以等待到上一次时间后继续生成。
     *
     * 如果超过 5ms，说明服务器时钟异常，直接拒绝生成。
     */
    private static final long MAX_CLOCK_BACKWARD_MS = 5L;

    /**
     * 数据中心 ID。
     *
     * 生产环境通过环境变量配置。
     */
    @Value("${campus-runner.snowflake.datacenter-id:1}")
    private long datacenterId;

    /**
     * 机器 ID。
     *
     * 多实例部署时，每个实例必须不同。
     */
    @Value("${campus-runner.snowflake.worker-id:1}")
    private long workerId;

    /**
     * 同一毫秒内的序列号。
     */
    private long sequence = 0L;

    /**
     * 上一次生成 ID 的毫秒时间戳。
     */
    private long lastTimestamp = -1L;

    /**
     * 启动时校验配置。
     */
    @PostConstruct
    public void init() {
        if (datacenterId < 0 || datacenterId > MAX_DATACENTER_ID) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "snowflake.datacenter-id 必须在 0 到 31 之间"
            );
        }

        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "snowflake.worker-id 必须在 0 到 31 之间"
            );
        }
    }

    /**
     * 生成下一个雪花 ID。
     *
     * 为什么使用 synchronized：
     * 1. sequence 和 lastTimestamp 是共享变量。
     * 2. 多线程同时生成 ID 时必须串行修改这两个变量。
     * 3. 这个锁只保护极短逻辑，不会成为你当前项目的性能瓶颈。
     *
     * @return 全局唯一 Long ID
     */
    public synchronized long nextId() {

        long currentTimestamp =
                currentTimeMillis();

        /*
         * 处理时钟回拨。
         *
         * 例如：
         * 上一次生成 ID 的时间是 1000ms，
         * 现在系统时间突然变成 998ms。
         *
         * 如果直接继续生成，可能和之前的 ID 重复。
         */
        if (currentTimestamp < lastTimestamp) {

            long offset =
                    lastTimestamp - currentTimestamp;

            if (offset <= MAX_CLOCK_BACKWARD_MS) {
                currentTimestamp =
                        waitUntil(lastTimestamp);
            } else {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "系统时钟回拨超过 "
                                + MAX_CLOCK_BACKWARD_MS
                                + "ms，拒绝生成雪花ID"
                );
            }
        }

        /*
         * 如果还在同一毫秒内，则 sequence 自增。
         */
        if (currentTimestamp == lastTimestamp) {

            sequence =
                    (sequence + 1)
                            & SEQUENCE_MASK;

            /*
             * 如果同一毫秒内已经生成了 4096 个 ID，
             * sequence 会回到 0。
             *
             * 此时必须等到下一毫秒再生成，
             * 否则就会重复。
             */
            if (sequence == 0L) {
                currentTimestamp =
                        waitUntilNextMillis(
                                lastTimestamp
                        );
            }

        } else {

            /*
             * 新的一毫秒，从 0 开始。
             */
            sequence = 0L;
        }

        lastTimestamp =
                currentTimestamp;

        /*
         * 组装 64 位 ID。
         *
         * 例如：
         * 时间戳部分左移 22 位；
         * datacenterId 左移 17 位；
         * workerId 左移 12 位；
         * sequence 放在最后 12 位。
         */
        return ((currentTimestamp - EPOCH)
                << TIMESTAMP_LEFT_SHIFT)
                | (datacenterId
                << DATACENTER_ID_SHIFT)
                | (workerId
                << WORKER_ID_SHIFT)
                | sequence;
    }

    private long currentTimeMillis() {
        return System.currentTimeMillis();
    }

    /**
     * 等待到指定时间戳。
     */
    private long waitUntil(long targetTimestamp) {

        long timestamp =
                currentTimeMillis();

        while (timestamp < targetTimestamp) {
            timestamp =
                    currentTimeMillis();
        }

        return timestamp;
    }

    /**
     * 等待下一毫秒。
     */
    private long waitUntilNextMillis(
            long lastTimestamp) {

        long timestamp =
                currentTimeMillis();

        while (timestamp <= lastTimestamp) {
            timestamp =
                    currentTimeMillis();
        }

        return timestamp;
    }
}