package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 管理员投诉分页查询参数。
 */
@Data
public class AdminComplaintPageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    private Long schoolId;

    private Long campusId;

    private String complaintNo;

    private String orderNo;

    private Long userId;

    private Long runnerId;

    private Integer complaintType;

    private Integer complaintStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}