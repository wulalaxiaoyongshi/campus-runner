package com.campus.runner.modules.location.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改地点请求体。
 *
 * 对应接口：
 * PUT /admin-api/v1/locations/{locationId}
 *
 * 业务规则：
 * 1. 不允许修改 locationCode。
 * 2. 不允许修改 schoolId/campusId。
 * 3. 允许修改名称、类型、父级、地址、时间、状态、排序、备注。
 */
@Data
public class LocationUpdateRequest {

    /**
     * 地点名称。
     */
    @Size(max = 128, message = "地点名称长度不能超过 128 位")
    private String locationName;

    /**
     * 地点类型：1快递站，2宿舍楼，3教学楼，4食堂，5公共区域。
     */
    @Min(value = 1, message = "地点类型只能是 1 到 5")
    @Max(value = 5, message = "地点类型只能是 1 到 5")
    private Integer locationType;

    /**
     * 父级地点 ID，0 表示无父级。
     */
    private Long parentId;

    /**
     * 详细地址描述。
     */
    @Size(max = 255, message = "详细地址长度不能超过 255 位")
    private String addressDetail;

    /**
     * 开放时间，例如 08:00 或 08:00:00。
     *
     * 传空字符串表示清空。
     */
    private String openTime;

    /**
     * 关闭时间，例如 22:00 或 22:00:00。
     *
     * 传空字符串表示清空。
     */
    private String closeTime;

    /**
     * 地点状态：0禁用，1启用。
     */
    @Min(value = 0, message = "地点状态只能是 0 或 1")
    @Max(value = 1, message = "地点状态只能是 0 或 1")
    private Integer locationStatus;

    /**
     * 排序号。
     */
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortNo;

    /**
     * 备注。
     */
    @Size(max = 255, message = "备注长度不能超过 255 位")
    private String remark;
}