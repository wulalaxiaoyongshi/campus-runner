package com.campus.runner.modules.organization.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改校区信息请求体。
 *
 * 对应接口：
 * PUT /admin-api/v1/campuses/{campusId}
 *
 * 严格按照接口文档字段实现：
 * 1. campusName
 * 2. addressDetail
 * 3. campusStatus
 *
 * 不包含：
 * 1. schoolId
 * 2. campusCode
 * 3. remark
 */
@Data
public class CampusUpdateRequest {

    /**
     * 校区名称。
     */
    @Size(min = 2, max = 128, message = "校区名称长度必须在 2 到 128 个字符之间")
    private String campusName;

    /**
     * 校区详细地址。
     */
    @Size(max = 255, message = "校区详细地址长度不能超过 255 个字符")
    private String addressDetail;

    /**
     * 校区状态：0 禁用，1 启用。
     */
    @Min(value = 0, message = "校区状态只能是 0 或 1")
    @Max(value = 1, message = "校区状态只能是 0 或 1")
    private Integer campusStatus;
}