package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminRefundPageQueryDTO;
import com.campus.runner.modules.order.vo.AdminRefundPageVO;

/**
 * 管理端退款流水服务。
 */
public interface AdminRefundService {

    /**
     * 分页查询退款流水。
     */
    PageResult<AdminRefundPageVO> pageRefunds(
            AdminRefundPageQueryDTO queryDTO
    );
}