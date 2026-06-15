package com.campus.runner.modules.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class RunnerOrderHallPageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    /**
     * 订单分类。
     */
    private Long categoryId;

    /**
     * 取件地点。
     */
    private Long pickupLocationId;

    /**
     * 送达地点。
     */
    private Long deliveryLocationId;

    /**
     * 最晚创建时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 最早创建时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}