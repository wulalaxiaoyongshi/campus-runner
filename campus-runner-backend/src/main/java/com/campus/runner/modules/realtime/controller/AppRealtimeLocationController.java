package com.campus.runner.modules.realtime.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.realtime.dto.LocationTrackQueryDTO;
import com.campus.runner.modules.realtime.dto.RunnerLocationReportRequest;
import com.campus.runner.modules.realtime.service.AppRealtimeLocationService;
import com.campus.runner.modules.realtime.vo.RunnerLocationTrackListVO;
import com.campus.runner.modules.realtime.vo.RunnerLocationVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端实时位置接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppRealtimeLocationController {

    private final AppRealtimeLocationService
            appRealtimeLocationService;

    /**
     * 跑腿员上报当前位置。
     *
     * PUT /app-api/v1/runner/location
     */
    @PutMapping("/runner/location")
    public Result<RunnerLocationVO> reportRunnerLocation(
            @Valid @RequestBody
            RunnerLocationReportRequest request) {

        return Result.success(
                appRealtimeLocationService
                        .reportRunnerLocation(request)
        );
    }

    /**
     * 查询订单跑腿员最新位置。
     *
     * GET /app-api/v1/orders/{orderId}/runner-location
     */
    @GetMapping("/orders/{orderId}/runner-location")
    public Result<RunnerLocationVO> getRunnerLatestLocation(
            @PathVariable Long orderId) {

        return Result.success(
                appRealtimeLocationService
                        .getRunnerLatestLocation(orderId)
        );
    }

    /**
     * 查询订单跑腿员轨迹。
     *
     * GET /app-api/v1/orders/{orderId}/location-tracks
     */
    @GetMapping("/orders/{orderId}/location-tracks")
    public Result<RunnerLocationTrackListVO> getOrderLocationTracks(
            @PathVariable Long orderId,
            LocationTrackQueryDTO queryDTO) {

        return Result.success(
                appRealtimeLocationService
                        .getOrderLocationTracks(
                                orderId,
                                queryDTO
                        )
        );
    }
}