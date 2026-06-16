package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminPaymentPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminPaymentPageVO;

/**
 * 管理端支付流水服务。
 */
public interface AdminPaymentService {

    /**
     * 分页查询支付流水。
     */
    PageResult<AdminPaymentPageVO> pagePayments(
            AdminPaymentPageQueryDTO queryDTO
    );
}