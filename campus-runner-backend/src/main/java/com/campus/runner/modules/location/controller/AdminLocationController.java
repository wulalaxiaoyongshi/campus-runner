package com.campus.runner.modules.location.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.location.dto.LocationCreateRequest;
import com.campus.runner.modules.location.dto.LocationQueryDTO;
import com.campus.runner.modules.location.dto.LocationStatusUpdateRequest;
import com.campus.runner.modules.location.dto.LocationUpdateRequest;
import com.campus.runner.modules.location.service.LocationService;
import com.campus.runner.modules.location.vo.AdminLocationVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 后台地点管理接口。
 *
 * 技术点：
 * 1. Spring MVC REST Controller。
 * 2. Sa-Token 登录校验：StpKit.ADMIN.checkLogin()。
 * 3. Sa-Token 权限校验：StpKit.ADMIN.checkPermission(...)。
 * 4. Bean Validation：@Valid、@Positive。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/locations")
@RequiredArgsConstructor
public class AdminLocationController {

    private final LocationService locationService;

    /**
     * 查询地点列表。
     *
     * 权限码：
     * location:list
     *
     * @param queryDTO 查询条件
     * @return 地点列表
     */
    @GetMapping
    public Result<List<AdminLocationVO>> listLocations(@Valid LocationQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.LOCATION_LIST);

        return Result.success(locationService.listAdminLocations(queryDTO));
    }

    /**
     * 新增地点。
     *
     * 权限码：
     * location:create
     *
     * @param request 新增请求
     * @return 是否成功
     */
    @PostMapping
    public Result<Boolean> createLocation(@Valid @RequestBody LocationCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.LOCATION_CREATE);

        return Result.success(locationService.createLocation(request));
    }

    /**
     * 修改地点。
     *
     * 权限码：
     * location:update
     *
     * @param locationId 地点 ID
     * @param request 修改请求
     * @return 是否成功
     */
    @PutMapping("/{locationId}")
    public Result<Boolean> updateLocation(
            @PathVariable @Positive(message = "地点ID必须大于0") Long locationId,
            @Valid @RequestBody LocationUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.LOCATION_UPDATE);

        return Result.success(locationService.updateLocation(locationId, request));
    }

    /**
     * 删除地点。
     *
     * 权限码：
     * location:delete
     *
     * @param locationId 地点 ID
     * @return 是否成功
     */
    @DeleteMapping("/{locationId}")
    public Result<Boolean> deleteLocation(
            @PathVariable @Positive(message = "地点ID必须大于0") Long locationId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.LOCATION_DELETE);

        return Result.success(locationService.deleteLocation(locationId));
    }

    /**
     * 启用或禁用地点。
     *
     * 权限码：
     * location:status
     *
     * @param locationId 地点 ID
     * @param request 状态请求
     * @return 是否成功
     */
    @PatchMapping("/{locationId}/status")
    public Result<Boolean> updateLocationStatus(
            @PathVariable @Positive(message = "地点ID必须大于0") Long locationId,
            @Valid @RequestBody LocationStatusUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.LOCATION_STATUS);

        return Result.success(locationService.updateLocationStatus(locationId, request));
    }
}