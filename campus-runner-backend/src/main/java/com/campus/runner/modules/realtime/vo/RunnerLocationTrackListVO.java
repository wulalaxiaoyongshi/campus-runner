package com.campus.runner.modules.realtime.vo;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 订单轨迹列表 VO。
 */
@Data
@Builder
public class RunnerLocationTrackListVO {

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    private String runnerName;

    private Integer totalPoints;

    private List<RunnerLocationTrackVO> tracks;
}