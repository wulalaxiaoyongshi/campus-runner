package com.campus.runner.modules.organization.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改学校信息请求体。
 *
 * 对应接口：
 * PUT /admin-api/v1/schools/{schoolId}
 *
 * 严格按照接口文档字段实现：
 * 1. schoolName
 * 2. province
 * 3. city
 * 4. addressDetail
 * 5. schoolStatus
 *
 * 不包含：
 * 1. schoolCode
 * 2. schoolLogo
 * 3. remark
 */
@Data
public class SchoolUpdateRequest {

    /**
     * 学校名称。
     */
    @Size(min = 2, max = 128, message = "学校名称长度必须在 2 到 128 个字符之间")
    private String schoolName;

    /**
     * 省份。
     */
    @Size(max = 64, message = "省份长度不能超过 64 个字符")
    private String province;

    /**
     * 城市。
     */
    @Size(max = 64, message = "城市长度不能超过 64 个字符")
    private String city;

    /**
     * 学校详细地址。
     */
    @Size(max = 255, message = "学校详细地址长度不能超过 255 个字符")
    private String addressDetail;

    /**
     * 学校状态：0 禁用，1 启用。
     */
    @Min(value = 0, message = "学校状态只能是 0 或 1")
    @Max(value = 1, message = "学校状态只能是 0 或 1")
    private Integer schoolStatus;
}