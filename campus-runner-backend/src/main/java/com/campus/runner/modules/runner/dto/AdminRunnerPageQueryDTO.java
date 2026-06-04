package com.campus.runner.modules.runner.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台跑腿员分页查询。
 */
@Data
public class AdminRunnerPageQueryDTO {

    @Min(value = 1, message = "页码必须大于0")
    private Long pageNo = 1L;

    @Min(value = 1, message = "每页数量必须大于0")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    private Long schoolId;

    private Long campusId;

    @Size(max = 32, message = "真实姓名长度不能超过32位")
    private String realName;

    @Size(max = 20, message = "手机号长度不能超过20位")
    private String phone;

    @Size(max = 64, message = "学号长度不能超过64位")
    private String studentNo;

    @Size(max = 128, message = "学院长度不能超过128位")
    private String college;

    /**
     * 只允许 2 已认证、4 已冻结。
     */
    private Integer runnerStatus;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}