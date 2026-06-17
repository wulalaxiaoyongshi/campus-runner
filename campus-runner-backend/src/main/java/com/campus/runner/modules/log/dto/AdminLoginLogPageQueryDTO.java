package com.campus.runner.modules.log.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 管理端登录日志分页查询参数。
 */
@Data
public class AdminLoginLogPageQueryDTO {

    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     *
     * login_log 本身没有学校字段，
     * 查询时通过用户表或管理员表进行关联过滤。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 登录用户 ID。
     */
    private Long loginUserId;

    /**
     * 登录用户类型：
     * 1 小程序用户
     * 2 管理员
     */
    private Integer loginUserType;

    /**
     * 登录账号。
     */
    @Size(max = 128, message = "登录账号不能超过128位")
    private String loginAccount;

    /**
     * 登录 IP。
     */
    @Size(max = 64, message = "登录IP不能超过64位")
    private String loginIp;

    /**
     * 登录状态：
     * 0 失败
     * 1 成功
     */
    private Integer loginStatus;

    /**
     * Trace ID。
     */
    @Size(max = 128, message = "traceId不能超过128位")
    private String traceId;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}