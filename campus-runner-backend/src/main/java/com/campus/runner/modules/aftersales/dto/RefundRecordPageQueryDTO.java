package com.campus.runner.modules.aftersales.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * App 端退款记录分页查询 DTO。
 */
@Data
public class RefundRecordPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private Long orderId;

    private String orderNo;

    private String refundNo;

    private Integer refundStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}