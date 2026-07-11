package com.campus.runner.modules.eta.service;

import com.campus.runner.modules.eta.dto.EtaEstimateDTO;
import com.campus.runner.modules.eta.dto.EtaHistoryQueryDTO;
import com.campus.runner.modules.eta.vo.EtaEstimateVO;
import com.campus.runner.modules.eta.vo.EtaHistoryListVO;

/**
 * App 端 ETA 服务。
 *
 * 对应 AppEta 3 个接口：
 * 1. 下单前估算配送 ETA。
 * 2. 查询订单最新 ETA。
 * 3. 查询订单 ETA 变化记录。
 */
public interface AppEtaService {

    /**
     * 下单前估算配送 ETA。
     *
     * POST /app-api/v1/eta/estimate
     */
    EtaEstimateVO estimateBeforeOrder(
            EtaEstimateDTO estimateDTO
    );

    /**
     * 查询订单最新 ETA。
     *
     * GET /app-api/v1/orders/{orderId}/eta
     */
    EtaEstimateVO getOrderLatestEta(
            Long orderId
    );

    /**
     * 查询订单 ETA 变化记录。
     *
     * GET /app-api/v1/orders/{orderId}/eta-history
     */
    EtaHistoryListVO getOrderEtaHistory(
            Long orderId,
            EtaHistoryQueryDTO queryDTO
    );
}