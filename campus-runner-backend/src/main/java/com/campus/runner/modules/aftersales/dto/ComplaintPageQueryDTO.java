package com.campus.runner.modules.aftersales.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 投诉分页查询 DTO。
 *
 * App 端只查自己的投诉；
 * Admin 端如果需要查投诉原始记录，也可复用。
 */
@Data
public class ComplaintPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private String complaintNo;

    private Long orderId;

    private String orderNo;

    private Integer complaintType;

    private Integer complaintStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}