package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminCloseOrderDTO;
import com.campus.runner.modules.order.dto.AdminForceCancelOrderDTO;
import com.campus.runner.modules.order.dto.AdminForceCompleteOrderDTO;
import com.campus.runner.modules.order.dto.AdminInterveneOrderDTO;
import com.campus.runner.modules.order.dto.AdminOrderPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminOrderOperationVO;
import com.campus.runner.modules.order.vo.AdminOrderPageVO;
import com.campus.runner.modules.order.vo.OrderAdminDetailVO;
import com.campus.runner.modules.order.vo.OrderStatusLogVO;

import java.util.List;

/**
 * 后台订单服务接口。
 * @author cjy
 */
public interface AdminOrderService {

    /**
     * 后台分页查询订单。
     */
    PageResult<AdminOrderPageVO> pageOrders(AdminOrderPageQueryDTO queryDTO);

    /**
     * 后台查询订单详情。
     */
    OrderAdminDetailVO getOrderDetail(Long orderId);

    /**
     * 后台查询订单状态日志。
     */
    List<OrderStatusLogVO> listStatusLogs(Long orderId);

    /**
     * 管理员介入订单。
     */
    AdminOrderOperationVO interveneOrder(Long orderId, AdminInterveneOrderDTO interveneDTO);

    /**
     * 管理员强制取消订单。
     */
    AdminOrderOperationVO forceCancelOrder(Long orderId, AdminForceCancelOrderDTO cancelDTO);

    /**
     * 管理员强制完成订单。
     */
    AdminOrderOperationVO forceCompleteOrder(Long orderId, AdminForceCompleteOrderDTO completeDTO);

    /**
     * 管理员关闭订单。
     */
    AdminOrderOperationVO closeOrder(Long orderId, AdminCloseOrderDTO closeDTO);
}