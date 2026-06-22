package com.campus.runner.modules.timeout.service;

import com.campus.runner.modules.timeout.vo.OrderTimeoutConsumeResultVO;
import org.apache.rocketmq.common.message.MessageExt;

/**
 * 订单超时消息消费服务。
 *
 * 作用：
 * 1. 处理 RocketMQ 到期投递的订单超时消息。
 * 2. 抢占 order_timeout_task。
 * 3. 二次检查 campus_order。
 * 4. 自动关闭仍未支付的订单。
 * 5. 记录消费幂等。
 * 6. 失败时写入业务告警。
 */
public interface OrderTimeoutConsumeService {

    /**
     * 消费订单超时消息。
     *
     * @param messageExt RocketMQ 原始消息
     * @return 消费结果
     */
    OrderTimeoutConsumeResultVO consume(
            MessageExt messageExt
    );
}