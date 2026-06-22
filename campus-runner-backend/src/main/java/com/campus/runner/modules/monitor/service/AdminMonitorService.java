package com.campus.runner.modules.monitor.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.monitor.dto.AlertAcknowledgeRequest;
import com.campus.runner.modules.monitor.dto.AlertResolveRequest;
import com.campus.runner.modules.monitor.dto.BusinessAlertPageQueryDTO;
import com.campus.runner.modules.monitor.vo.AdminMonitorOverviewVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertDetailVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertHandleResultVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertPageVO;

/**
 * 管理端监控告警服务。
 */
public interface AdminMonitorService {

    /**
     * 查询监控概览。
     */
    AdminMonitorOverviewVO getOverview();

    /**
     * 分页查询业务告警。
     */
    PageResult<BusinessAlertPageVO> pageAlerts(
            BusinessAlertPageQueryDTO queryDTO
    );

    /**
     * 查询告警详情。
     */
    BusinessAlertDetailVO getAlertDetail(
            Long alertId
    );

    /**
     * 确认告警。
     */
    BusinessAlertHandleResultVO acknowledgeAlert(
            Long alertId,
            AlertAcknowledgeRequest request
    );

    /**
     * 解决告警。
     */
    BusinessAlertHandleResultVO resolveAlert(
            Long alertId,
            AlertResolveRequest request
    );
}