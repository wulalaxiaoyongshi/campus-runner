package com.campus.runner.modules.admin.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理员分页查询请求 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/admins
 *
 * 作用：
 * 1. 接收管理员分页查询参数。
 * 2. 对 pageNo、pageSize、adminStatus 做参数校验。
 * 3. 与项目现有 PageResult 的 Long 类型保持一致。
 */
@Data
public class AdminPageQueryDTO {

    /**
     * 当前页码。
     *
     * 接口文档字段：pageNo。
     * 默认值：1。
     */
    @Min(value = 1, message = "pageNo 不能小于 1")
    private Long pageNo = 1L;

    /**
     * 每页条数。
     *
     * 接口文档字段：pageSize。
     * 默认值：10。
     * 最大值：100。
     */
    @Min(value = 1, message = "pageSize 不能小于 1")
    @Max(value = 100, message = "pageSize 不能超过 100")
    private Long pageSize = 10L;

    /**
     * 管理员用户名。
     *
     * 接口文档字段：username。
     * 支持按用户名查询。
     */
    @Size(max = 64, message = "username 长度不能超过 64 个字符")
    private String username;

    /**
     * 管理员状态。
     *
     * 接口文档字段：adminStatus。
     * 0 表示禁用。
     * 1 表示正常。
     */
    @Min(value = 0, message = "adminStatus 只能是 0 或 1")
    @Max(value = 1, message = "adminStatus 只能是 0 或 1")
    private Integer adminStatus;
}