package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 小程序分页查询我的风控申诉 DTO。
 */
@Data
public class RiskAppealPageQueryDTO {

    @Min(value = 1, message = "pageNo最小为1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "pageSize最小为1")
    @Max(value = 100, message = "pageSize最大为100")
    private Long pageSize = 10L;

    /**
     * 申诉状态：0待处理，1处理中，2通过，3驳回，4关闭。
     */
    private Integer appealStatus;
}