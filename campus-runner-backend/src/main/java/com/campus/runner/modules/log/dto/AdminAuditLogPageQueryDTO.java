package com.campus.runner.modules.log.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 管理员操作日志分页查询参数。
 */
@Data
public class AdminAuditLogPageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     *
     * 普通管理员只能传自己的学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 操作管理员 ID。
     */
    private Long adminId;

    /**
     * 管理员用户名。
     */
    @Size(max = 64, message = "管理员用户名不能超过64位")
    private String adminUsername;

    /**
     * 模块名称。
     */
    @Size(max = 64, message = "模块名称不能超过64位")
    private String moduleName;

    /**
     * 操作类型。
     */
    @Size(max = 64, message = "操作类型不能超过64位")
    private String operationType;

    /**
     * 业务编号。
     */
    @Size(max = 64, message = "业务编号不能超过64位")
    private String bizNo;

    /**
     * 操作结果：
     * 0 失败
     * 1 成功
     */
    private Integer successFlag;

    /**
     * Trace ID。
     */
    @Size(max = 128, message = "traceId不能超过128位")
    private String traceId;

    /**
     * 操作开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 操作结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}