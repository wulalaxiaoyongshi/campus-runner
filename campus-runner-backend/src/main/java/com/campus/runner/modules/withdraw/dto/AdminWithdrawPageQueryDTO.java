package com.campus.runner.modules.withdraw.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 管理端提现分页查询参数。
 */
@Data
public class AdminWithdrawPageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 超级管理员可指定学校。
     */
    private Long schoolId;

    /**
     * 超级管理员可指定校区。
     */
    private Long campusId;

    @Size(max = 64, message = "提现编号不能超过64位")
    private String withdrawNo;

    private Long userId;

    private Long walletId;

    private Integer withdrawStatus;

    private Integer withdrawAccountType;

    private Long auditUser;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}