package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.util.List;

/**
 * 订单 ETA 历史列表返回对象。
 */
@Data
public class EtaHistoryListVO {

    /**
     * 订单 ID。
     */
    private Long orderId;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 历史记录数量。
     */
    private Integer total;

    /**
     * ETA 历史记录。
     */
    private List<EtaEstimateVO> records;
}