package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminCancelRequestHandleDTO;
import com.campus.runner.modules.order.dto.AdminCancelRequestPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminCancelRequestHandleVO;
import com.campus.runner.modules.order.vo.AdminCancelRequestPageVO;

/**
 * 后台订单取消申请服务。
 */
public interface AdminOrderCancelService {

    /**
     * 分页查询订单取消申请。
     */
    PageResult<AdminCancelRequestPageVO> pageCancelRequests(
            AdminCancelRequestPageQueryDTO queryDTO
    );

    /**
     * 管理员处理订单取消申请。
     */
    AdminCancelRequestHandleVO handleCancelRequest(
            Long cancelRequestId,
            AdminCancelRequestHandleDTO handleDTO
    );
}