package com.campus.runner.modules.realtime.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 订单位置轨迹查询。
 */
@Data
public class LocationTrackQueryDTO {

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;

    /**
     * 最多返回点数。
     */
    private Long limit = 500L;

    /**
     * 是否包含异常点。
     */
    private Boolean includeAbnormal = false;
}