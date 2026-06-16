package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminOrderFundPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminOrderFundPageVO;

/**
 * 管理端订单资金服务。
 */
public interface AdminOrderFundService {

    /**
     * 分页查询订单资金记录。
     */
    PageResult<AdminOrderFundPageVO> pageOrderFunds(
            AdminOrderFundPageQueryDTO queryDTO
    );
}