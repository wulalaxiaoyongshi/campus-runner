package com.campus.runner.modules.risk.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.risk.dto.RiskAppealCreateDTO;
import com.campus.runner.modules.risk.dto.RiskAppealPageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskDeviceContextReportDTO;
import com.campus.runner.modules.risk.vo.RiskAppealVO;
import com.campus.runner.modules.risk.vo.RiskDeviceContextVO;

/**
 * P09 小程序端风控 Service。
 */
public interface AppRiskService {

    /**
     * 提交风控申诉。
     */
    RiskAppealVO submitAppeal(
            RiskAppealCreateDTO createDTO
    );

    /**
     * 分页查询我的风控申诉。
     */
    PageResult<RiskAppealVO> pageMyAppeals(
            RiskAppealPageQueryDTO queryDTO
    );

    /**
     * 上报设备上下文。
     */
    RiskDeviceContextVO reportDeviceContext(
            RiskDeviceContextReportDTO reportDTO
    );
}