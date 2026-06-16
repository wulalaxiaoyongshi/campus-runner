package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台订单取消申请分页查询参数。
 */
@Data
public class AdminCancelRequestPageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     *
     * 普通管理员只能查询自己所属学校。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 普通管理员只能查询自己所属校区。
     */
    private Long campusId;

    /**
     * 取消申请编号。
     */
    private String cancelNo;

    /**
     * 订单编号。
     */
    private String orderNo;

    /**
     * 申请人类型：
     * 1 用户
     * 2 跑腿员
     * 3 管理员
     *
     * 管理员待处理的通常是跑腿员申请。
     */
    private Integer requesterType;

    /**
     * 申请人 ID。
     */
    private Long requesterId;

    /**
     * 取消原因类型。
     */
    private Integer cancelReasonType;

    /**
     * 取消申请状态。
     */
    private Integer cancelStatus;

    /**
     * 开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}