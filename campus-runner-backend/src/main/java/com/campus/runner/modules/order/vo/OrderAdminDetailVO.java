package com.campus.runner.modules.order.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 后台订单详情聚合 VO。
 *
 * 说明：
 * 后台详情比 App 详情多支付、退款、状态日志等管理信息。
 */
@Data
@Builder
public class OrderAdminDetailVO {

    private OrderDetailVO order;

    private List<PaymentBriefVO> payments;

    private List<RefundBriefVO> refunds;

    private List<OrderStatusLogVO> statusLogs;
}