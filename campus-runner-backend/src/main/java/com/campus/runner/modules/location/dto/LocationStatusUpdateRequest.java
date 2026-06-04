package com.campus.runner.modules.location.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 修改地点状态请求体。
 *
 * 对应接口：
 * PATCH /admin-api/v1/locations/{locationId}/status
 */
@Data
public class LocationStatusUpdateRequest {

    /**
     * 地点状态：0禁用，1启用。
     */
    @NotNull(message = "地点状态不能为空")
    @Min(value = 0, message = "地点状态只能是 0 或 1")
    @Max(value = 1, message = "地点状态只能是 0 或 1")
    private Integer locationStatus;
}