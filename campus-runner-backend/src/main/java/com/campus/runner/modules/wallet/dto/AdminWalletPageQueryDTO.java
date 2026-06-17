package com.campus.runner.modules.wallet.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台钱包账户分页查询参数。
 */
@Data
public class AdminWalletPageQueryDTO {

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
     * 钱包账户编号。
     */
    @Size(max = 64, message = "钱包账户编号不能超过64位")
    private String accountNo;

    /**
     * 钱包所属用户 ID。
     */
    private Long userId;

    /**
     * 钱包账户状态。
     *
     * 具体值以 WalletAccountStatusEnum 为准。
     */
    private Integer accountStatus;

    /**
     * 钱包创建开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 钱包创建结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}