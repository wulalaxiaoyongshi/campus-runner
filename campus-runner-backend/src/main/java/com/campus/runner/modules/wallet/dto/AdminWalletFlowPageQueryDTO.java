package com.campus.runner.modules.wallet.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台钱包流水分页查询参数。
 */
@Data
public class AdminWalletFlowPageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页记录数。
     */
    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 钱包 ID。
     */
    private Long walletId;

    /**
     * 钱包所属用户 ID。
     */
    private Long userId;

    /**
     * 业务编号。
     *
     * 可以是订单编号、提现编号等。
     */
    @Size(max = 64, message = "业务编号不能超过64位")
    private String bizNo;

    /**
     * 钱包流水类型。
     */
    private Integer flowType;

    /**
     * 资金方向。
     */
    private Integer direction;

    /**
     * 钱包流水状态。
     */
    private Integer flowStatus;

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