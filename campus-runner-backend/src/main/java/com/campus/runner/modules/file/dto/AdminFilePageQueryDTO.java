package com.campus.runner.modules.file.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台文件分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/files
 */
@Data
public class AdminFilePageQueryDTO {

    /**
     * 页码。
     */
    @Min(value = 1, message = "pageNo 不能小于 1")
    private Long pageNo = 1L;

    /**
     * 每页条数。
     */
    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * 原始文件名，支持模糊查询。
     */
    private String originalName;

    /**
     * 业务类型。
     */
    private Integer bizType;

    /**
     * 上传人 ID。
     */
    private Long uploaderId;

    /**
     * 上传人类型。
     */
    private Integer uploaderType;

    /**
     * 访问级别。
     */
    private Integer accessLevel;

    /**
     * 绑定状态。
     */
    private Integer bindStatus;

    /**
     * 文件状态。
     */
    private Integer fileStatus;

    /**
     * 创建开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 创建结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}