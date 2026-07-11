package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.util.List;

/**
 * 跑腿员订单推荐列表 VO。
 */
@Data
public class RunnerOrderRecommendationListVO {

    private Long runnerId;

    private Integer total;

    private Boolean fromCache;

    private List<RunnerOrderRecommendationVO> records;
}