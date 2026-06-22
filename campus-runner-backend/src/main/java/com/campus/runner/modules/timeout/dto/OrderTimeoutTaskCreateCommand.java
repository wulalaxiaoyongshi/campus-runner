package com.campus.runner.modules.timeout.dto;

import com.campus.runner.modules.order.entity.CampusOrder;
import lombok.Data;

/**
 * 订单超时任务创建命令。
 *
 * 注意：
 * 1. 这是内部命令对象，不是前端请求 DTO。
 * 2. 必须在创建订单事务内调用。
 * 3. RocketMQ 不在这里直接发送，而是通过 Outbox 后台发布。
 */
@Data
public class OrderTimeoutTaskCreateCommand {

    /**
     * 订单对象。
     */
    private CampusOrder order;

    /**
     * 规则编码。
     *
     * 当前默认：
     * WAIT_PAY_AUTO_CLOSE
     */
    private String ruleCode;

    /**
     * 操作人 ID。
     *
     * 用户创建订单时传 userId。
     * 系统补偿时传 0。
     */
    private Long operatorId;
}