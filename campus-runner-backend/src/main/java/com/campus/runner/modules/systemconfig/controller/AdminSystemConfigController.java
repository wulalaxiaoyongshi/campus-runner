package com.campus.runner.modules.systemconfig.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.systemconfig.dto.SystemConfigQueryDTO;
import com.campus.runner.modules.systemconfig.dto.SystemConfigUpdateRequest;
import com.campus.runner.modules.systemconfig.service.SystemConfigService;
import com.campus.runner.modules.systemconfig.vo.SystemConfigDetailVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigHistoryVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 后台系统配置管理接口。
 *
 * 技术点：
 * 1. Spring MVC REST Controller。
 * 2. Sa-Token 手动登录校验和权限校验。
 * 3. Bean Validation 参数校验。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/system-configs")
@RequiredArgsConstructor
public class AdminSystemConfigController {

    private final SystemConfigService systemConfigService;

    /**
     * 查询系统配置列表。
     *
     * 权限码：
     * system-config:list
     */
    @GetMapping
    public Result<List<SystemConfigVO>> listSystemConfigs(@Valid SystemConfigQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SYSTEM_CONFIG_LIST);

        return Result.success(systemConfigService.listSystemConfigs(queryDTO));
    }

    /**
     * 查询系统配置详情。
     *
     * 权限码：
     * system-config:detail
     *
     * 说明：
     * 1. 普通管理员不需要传 schoolId/campusId，服务端自动使用自己的学校和校区。
     * 2. 超级管理员如果需要查指定学校校区，可传 schoolId/campusId。
     */
    @GetMapping("/{configKey}")
    public Result<SystemConfigDetailVO> getSystemConfigDetail(@PathVariable String configKey,
                                                              @RequestParam(required = false) Long schoolId,
                                                              @RequestParam(required = false) Long campusId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SYSTEM_CONFIG_DETAIL);

        return Result.success(systemConfigService.getSystemConfigDetail(configKey, schoolId, campusId));
    }

    /**
     * 修改系统配置。
     *
     * 权限码：
     * system-config:update
     */
    @PutMapping("/{configKey}")
    public Result<Boolean> updateSystemConfig(@PathVariable String configKey,
                                              @RequestParam(required = false) Long schoolId,
                                              @RequestParam(required = false) Long campusId,
                                              @Valid @RequestBody SystemConfigUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SYSTEM_CONFIG_UPDATE);

        return Result.success(systemConfigService.updateSystemConfig(configKey, schoolId, campusId, request));
    }

    /**
     * 查询系统配置历史。
     *
     * 权限码：
     * system-config:history
     */
    @GetMapping("/{configKey}/histories")
    public Result<List<SystemConfigHistoryVO>> listSystemConfigHistories(@PathVariable String configKey,
                                                                         @RequestParam(required = false) Long schoolId,
                                                                         @RequestParam(required = false) Long campusId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SYSTEM_CONFIG_HISTORY);

        return Result.success(systemConfigService.listSystemConfigHistories(configKey, schoolId, campusId));
    }
}