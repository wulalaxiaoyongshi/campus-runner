package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.RunnerCancelOrderDTO;
import com.campus.runner.modules.order.dto.RunnerOrderActionDTO;
import com.campus.runner.modules.order.dto.RunnerOrderHallPageQueryDTO;
import com.campus.runner.modules.order.dto.RunnerOrderPageQueryDTO;
import com.campus.runner.modules.order.dto.RunnerOrderProofDTO;
import com.campus.runner.modules.order.vo.RunnerCancelRequestVO;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import com.campus.runner.modules.order.vo.RunnerOrderHallVO;
import com.campus.runner.modules.order.vo.RunnerOrderPageVO;

public interface AppRunnerOrderService {

    PageResult<RunnerOrderHallVO> pageOrderHall(
            RunnerOrderHallPageQueryDTO queryDTO
    );

    PageResult<RunnerOrderPageVO> pageMyRunnerOrders(
            RunnerOrderPageQueryDTO queryDTO
    );

    RunnerOrderActionVO acceptOrder(
            Long orderId,
            RunnerOrderActionDTO actionDTO
    );

    RunnerOrderActionVO pickupOrder(
            Long orderId,
            RunnerOrderProofDTO proofDTO
    );

    RunnerOrderActionVO startDelivery(
            Long orderId,
            RunnerOrderActionDTO actionDTO
    );

    RunnerOrderActionVO delivered(
            Long orderId,
            RunnerOrderProofDTO proofDTO
    );

    RunnerCancelRequestVO requestCancel(
            Long orderId,
            RunnerCancelOrderDTO cancelDTO
    );
}