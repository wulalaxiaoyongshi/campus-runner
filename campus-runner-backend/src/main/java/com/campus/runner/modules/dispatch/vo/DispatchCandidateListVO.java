package com.campus.runner.modules.dispatch.vo;

import lombok.Data;

import java.util.List;

/**
 * 订单候选跑腿员列表 VO。
 */
@Data
public class DispatchCandidateListVO {

    private Long orderId;

    private String orderNo;

    private Integer total;

    private Boolean fromCache;

    private List<DispatchTaskCandidateVO> candidates;
}