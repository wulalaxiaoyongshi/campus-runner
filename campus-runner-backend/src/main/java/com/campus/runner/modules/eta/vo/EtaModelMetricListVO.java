package com.campus.runner.modules.eta.vo;

import lombok.Data;

import java.util.List;

/**
 * ETA 模型指标列表返回对象。
 */
@Data
public class EtaModelMetricListVO {

    /**
     * 当前查询模型版本。
     */
    private String modelVersion;

    /**
     * 记录数量。
     */
    private Integer total;

    /**
     * 指标记录。
     */
    private List<EtaModelMetricVO> records;
}