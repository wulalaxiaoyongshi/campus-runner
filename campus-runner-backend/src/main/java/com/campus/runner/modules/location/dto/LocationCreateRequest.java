package com.campus.runner.modules.location.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增地点请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/locations
 *
 * 说明：
 * 1. 超级管理员可以传 schoolId/campusId。
 * 2. 普通管理员传了也会被服务端覆盖为自己的 schoolId/campusId。
 * 3. openTime/closeTime 使用字符串，是为了兼容前端传 "08:00" 或 "08:00:00"。
 */
@Data
public class LocationCreateRequest {

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 地点编码。
     */
    @NotBlank(message = "地点编码不能为空")
    @Size(max = 64, message = "地点编码长度不能超过 64 位")
    @Pattern(regexp = "^[A-Z0-9_]+$", message = "地点编码只能包含大写字母、数字和下划线")
    private String locationCode;

    /**
     * 地点名称。
     */
    @NotBlank(message = "地点名称不能为空")
    @Size(max = 128, message = "地点名称长度不能超过 128 位")
    private String locationName;

    /**
     * 地点类型：1快递站，2宿舍楼，3教学楼，4食堂，5公共区域。
     */
    @NotNull(message = "地点类型不能为空")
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
     */
    private String openTime;

    /**
     * 关闭时间，例如 22:00 或 22:00:00。
     */
    private String closeTime;

    /**
     * 地点状态：0禁用，1启用。
     */
    @NotNull(message = "地点状态不能为空")
    @Min(value = 0, message = "地点状态只能是 0 或 1")
    @Max(value = 1, message = "地点状态只能是 0 或 1")
    private Integer locationStatus;

    /**
     * 排序号。
     */
    @NotNull(message = "排序号不能为空")
    @Min(value = 0, message = "排序号不能小于 0")
    private Integer sortNo;

    /**
     * 备注。
     */
    @Size(max = 255, message = "备注长度不能超过 255 位")
    private String remark;
}