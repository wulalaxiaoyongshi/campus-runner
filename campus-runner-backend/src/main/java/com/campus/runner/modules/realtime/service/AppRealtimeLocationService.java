package com.campus.runner.modules.realtime.service;

import com.campus.runner.modules.realtime.dto.LocationTrackQueryDTO;
import com.campus.runner.modules.realtime.dto.RunnerLocationReportRequest;
import com.campus.runner.modules.realtime.vo.RunnerLocationTrackListVO;
import com.campus.runner.modules.realtime.vo.RunnerLocationVO;

/**
 * App 端实时位置服务。
 */
public interface AppRealtimeLocationService {

    /**
     * 跑腿员通过 REST 上报位置。
     */
    RunnerLocationVO reportRunnerLocation(
            RunnerLocationReportRequest request
    );

    /**
     * 跑腿员通过 WebSocket 上报位置。
     */
    RunnerLocationVO reportRunnerLocationByUserId(
            Long currentUserId,
            RunnerLocationReportRequest request
    );

    /**
     * 查询订单跑腿员最新位置。
     */
    RunnerLocationVO getRunnerLatestLocation(
            Long orderId
    );

    /**
     * 查询订单跑腿员轨迹。
     */
    RunnerLocationTrackListVO getOrderLocationTracks(
            Long orderId,
            LocationTrackQueryDTO queryDTO
    );
}