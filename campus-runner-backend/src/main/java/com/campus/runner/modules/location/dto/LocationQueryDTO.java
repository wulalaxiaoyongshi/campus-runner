package com.campus.runner.modules.location.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 后台地点查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/locations
 */
@Data
public class LocationQueryDTO {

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
     * 地点名称，模糊查询。
     */
    private String locationName;

    /**
     * 地点类型：1快递站，2宿舍楼，3教学楼，4食堂，5公共区域。
     */
    @Min(value = 1, message = "地点类型只能是 1 到 5")
    @Max(value = 5, message = "地点类型只能是 1 到 5")
    private Integer locationType;

    /**
     * 地点状态：0禁用，1启用。
     */
    @Min(value = 0, message = "地点状态只能是 0 或 1")
    @Max(value = 1, message = "地点状态只能是 0 或 1")
    private Integer locationStatus;

    /**
     * 父级地点 ID。
     */
    private Long parentId;
}