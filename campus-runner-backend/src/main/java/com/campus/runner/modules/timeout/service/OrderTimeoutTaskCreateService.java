package com.campus.runner.modules.timeout.service;

import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.timeout.dto.OrderTimeoutTaskCreateCommand;
import com.campus.runner.modules.timeout.vo.OrderTimeoutTaskCreateResultVO;

/**
 * 订单超时任务创建服务。
 *
 * 使用场景：
 * 1. 用户创建订单成功后创建待支付超时任务。
 * 2. 后续如果有其他超时规则，也统一从这里创建。
 *
 * 关键要求：
 * 1. 必须在外部业务事务内调用。
 * 2. 只创建 order_timeout_task 和 outbox_event。
 * 3. 不直接发送 RocketMQ。
 * 4. 发送 RocketMQ 由 Outbox 定时器负责。
 */
public interface OrderTimeoutTaskCreateService {

    /**
     * 创建待支付订单超时自动关闭任务。
     *
     * @param order      订单
     * @param operatorId 操作人 ID
     * @return 创建结果
     */
    OrderTimeoutTaskCreateResultVO createWaitPayTimeoutTask(
            CampusOrder order,
            Long operatorId
    );

    /**
     * 根据命令创建订单超时任务。
     *
     * @param command 创建命令
     * @return 创建结果
     */
    OrderTimeoutTaskCreateResultVO createTimeoutTask(
            OrderTimeoutTaskCreateCommand command
    );
}