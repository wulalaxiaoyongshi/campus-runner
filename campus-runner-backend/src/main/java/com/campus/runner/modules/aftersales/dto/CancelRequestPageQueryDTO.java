package com.campus.runner.modules.aftersales.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * App 端订单取消申请分页查询 DTO。
 */
@Data
public class CancelRequestPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private Long orderId;

    private String orderNo;

    private Integer requestStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}