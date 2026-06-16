package com.campus.runner.modules.order.service;

import com.campus.runner.modules.order.dto.AppComplaintCreateDTO;
import com.campus.runner.modules.order.vo.AppComplaintVO;

/**
 * 小程序投诉服务。
 */
public interface AppComplaintService {

    /**
     * 用户发起订单投诉。
     */
    AppComplaintVO createComplaint(
            Long orderId,
            AppComplaintCreateDTO createDTO
    );
}