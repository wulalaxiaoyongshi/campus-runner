package com.campus.runner.modules.systemconfig.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 系统配置列表查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/system-configs
 */
@Data
public class SystemConfigQueryDTO {

    /**
     * 学校 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 schoolId。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 campusId。
     */
    private Long campusId;

    /**
     * 配置键，支持模糊查询。
     */
    @Size(max = 128, message = "配置键长度不能超过128位")
    private String configKey;

    /**
     * 配置分组。
     */
    @Size(max = 64, message = "配置分组长度不能超过64位")
    private String configGroup;

    /**
     * 配置状态：0禁用，1启用。
     */
    @Min(value = 0, message = "配置状态只能是0或1")
    @Max(value = 1, message = "配置状态只能是0或1")
    private Integer configStatus;

    /**
     * 是否允许编辑：0否，1是。
     */
    @Min(value = 0, message = "是否允许编辑只能是0或1")
    @Max(value = 1, message = "是否允许编辑只能是0或1")
    private Integer editableFlag;
}