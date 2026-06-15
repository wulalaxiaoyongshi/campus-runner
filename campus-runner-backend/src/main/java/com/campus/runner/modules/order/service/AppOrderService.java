package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AppOrderPageQueryDTO;
import com.campus.runner.modules.order.dto.MockPayOrderDTO;
import com.campus.runner.modules.order.dto.OrderCreateDTO;
import com.campus.runner.modules.order.dto.UserCancelOrderDTO;
import com.campus.runner.modules.order.dto.UserConfirmOrderDTO;
import com.campus.runner.modules.order.vo.CancelOrderVO;
import com.campus.runner.modules.order.vo.ConfirmOrderVO;
import com.campus.runner.modules.order.vo.MockPayVO;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.order.vo.OrderDetailVO;
import com.campus.runner.modules.order.vo.OrderPageVO;
import com.campus.runner.modules.order.vo.OrderStatusLogVO;

import java.util.List;

/**
 * App 端订单服务接口。
 */
public interface AppOrderService {

    /**
     * 查询我的订单分页。
     */
    PageResult<OrderPageVO> pageMyOrders(AppOrderPageQueryDTO queryDTO);

    /**
     * 创建订单。
     */
    OrderCreateVO createOrder(OrderCreateDTO createDTO);

    /**
     * 查询订单详情。
     */
    OrderDetailVO getOrderDetail(Long orderId);

    /**
     * 模拟支付订单。
     */
    MockPayVO mockPay(Long orderId, MockPayOrderDTO payDTO);

    /**
     * 用户取消订单。
     */
    CancelOrderVO cancelOrder(Long orderId, UserCancelOrderDTO cancelDTO);

    /**
     * 用户确认订单完成。
     */
    ConfirmOrderVO confirmOrder(Long orderId, UserConfirmOrderDTO confirmDTO);

    /**
     * 查询订单状态日志。
     */
    List<OrderStatusLogVO> listStatusLogs(Long orderId);
}