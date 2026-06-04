package com.campus.runner.modules.organization.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.organization.dto.CampusUpdateRequest;
import com.campus.runner.modules.organization.dto.SchoolUpdateRequest;
import com.campus.runner.modules.organization.service.OrganizationService;
import com.campus.runner.modules.organization.vo.CampusVO;
import com.campus.runner.modules.organization.vo.SchoolVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 管理端学校与校区接口。
 *
 * 对应接口：
 * 1. GET /admin-api/v1/schools
 * 2. PUT /admin-api/v1/schools/{schoolId}
 * 3. GET /admin-api/v1/campuses
 * 4. PUT /admin-api/v1/campuses/{campusId}
 *
 * 技术点：
 * 1. Sa-Token：StpKit.ADMIN.checkLogin() 校验管理端登录。
 * 2. Sa-Token：StpKit.ADMIN.checkPermission(...) 校验后台权限码。
 * 3. Bean Validation：@Valid、@Positive 做参数校验。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1")
@RequiredArgsConstructor
public class AdminOrganizationController {

    private final OrganizationService organizationService;

    /**
     * 查询学校列表。
     *
     * 权限码：
     * school:list
     *
     * @return 学校列表
     */
    @GetMapping("/schools")
    public Result<List<SchoolVO>> listSchools() {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SCHOOL_LIST);

        return Result.success(organizationService.listSchools());
    }

    /**
     * 修改学校信息。
     *
     * 权限码：
     * school:update
     *
     * @param schoolId 学校 ID
     * @param request 修改请求
     * @return 是否成功
     */
    @PutMapping("/schools/{schoolId}")
    public Result<Boolean> updateSchool(@PathVariable @Positive(message = "学校ID必须大于0") Long schoolId,
                                        @Valid @RequestBody SchoolUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.SCHOOL_UPDATE);

        return Result.success(organizationService.updateSchool(schoolId, request));
    }

    /**
     * 查询校区列表。
     *
     * 权限码：
     * campus:list
     *
     * @return 校区列表
     */
    @GetMapping("/campuses")
    public Result<List<CampusVO>> listCampuses() {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CAMPUS_LIST);

        return Result.success(organizationService.listCampuses());
    }

    /**
     * 修改校区信息。
     *
     * 权限码：
     * campus:update
     *
     * @param campusId 校区 ID
     * @param request 修改请求
     * @return 是否成功
     */
    @PutMapping("/campuses/{campusId}")
    public Result<Boolean> updateCampus(@PathVariable @Positive(message = "校区ID必须大于0") Long campusId,
                                        @Valid @RequestBody CampusUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CAMPUS_UPDATE);

        return Result.success(organizationService.updateCampus(campusId, request));
    }
}