package com.campus.runner.modules.eta.service;

import com.campus.runner.modules.eta.dto.EtaBacktestStartDTO;
import com.campus.runner.modules.eta.dto.EtaConfigUpdateDTO;
import com.campus.runner.modules.eta.dto.EtaModelMetricQueryDTO;
import com.campus.runner.modules.eta.vo.EtaBacktestJobVO;
import com.campus.runner.modules.eta.vo.EtaConfigVO;
import com.campus.runner.modules.eta.vo.EtaModelMetricListVO;

/**
 * 后台 ETA 管理服务。
 *
 * 对应 AdminEta 4 个接口：
 * 1. 启动 ETA 回测任务。
 * 2. 查询 ETA 配置。
 * 3. 修改 ETA 配置。
 * 4. 查询 ETA 模型指标。
 */
public interface AdminEtaService {

    /**
     * 启动 ETA 回测任务。
     *
     * POST /admin-api/v1/eta/backtests
     */
    EtaBacktestJobVO startBacktest(
            EtaBacktestStartDTO startDTO
    );

    /**
     * 查询 ETA 配置。
     *
     * GET /admin-api/v1/eta/config
     */
    EtaConfigVO getConfig();

    /**
     * 修改 ETA 配置。
     *
     * PUT /admin-api/v1/eta/config
     */
    EtaConfigVO updateConfig(
            EtaConfigUpdateDTO updateDTO
    );

    /**
     * 查询 ETA 模型指标。
     *
     * GET /admin-api/v1/eta/model-metrics
     */
    EtaModelMetricListVO getModelMetrics(
            EtaModelMetricQueryDTO queryDTO
    );
}