package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 管理端财务流水分页查询公共参数。
 *
 * 支付流水、退款流水、订单资金记录、平台收入流水
 * 都继承该查询对象。
 */
@Data
public abstract class AdminFinancePageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页记录数量。
     */
    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     *
     * 普通管理员只能查询自己所在学校。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 普通管理员只能查询自己所在校区。
     */
    private Long campusId;

    /**
     * 查询开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 查询结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}