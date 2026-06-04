package com.campus.runner.modules.category.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.category.dto.CategoryCreateRequest;
import com.campus.runner.modules.category.dto.CategoryQueryDTO;
import com.campus.runner.modules.category.dto.CategoryStatusUpdateRequest;
import com.campus.runner.modules.category.dto.CategoryUpdateRequest;
import com.campus.runner.modules.category.service.CategoryService;
import com.campus.runner.modules.category.vo.AdminCategoryVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * @author cjy
 * 后台分类管理接口。
 * 技术点：
 * 1. Spring MVC REST Controller。
 * 2. Sa-Token 登录校验：StpKit.ADMIN.checkLogin()。
 * 3. Sa-Token 权限校验：checkPermission。
 * 4. Bean Validation：@Valid、@Positive。
 */
@Validated
@RestController
@RequestMapping("/admin-api/v1/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final CategoryService categoryService;

    /**
     * 查询分类列表。
     * 权限码：
     * category:list
     *
     * @param queryDTO 查询条件
     * @return 分类列表
     */
    @GetMapping
    public Result<List<AdminCategoryVO>> listCategories(@Valid CategoryQueryDTO queryDTO) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CATEGORY_LIST);

        return Result.success(categoryService.listAdminCategories(queryDTO));
    }

    /**
     * 新增分类。
     * 权限码：
     * category:create
     *
     * @param request 新增请求
     * @return 是否成功
     */
    @PostMapping
    public Result<Boolean> createCategory(@Valid @RequestBody CategoryCreateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CATEGORY_CREATE);

        return Result.success(categoryService.createCategory(request));
    }

    /**
     * 修改分类。
     * 权限码：
     * category:update
     *
     * @param categoryId 分类 ID
     * @param request 修改请求
     * @return 是否成功
     */
    @PutMapping("/{categoryId}")
    public Result<Boolean> updateCategory(@PathVariable @Positive(message = "分类ID必须大于0") Long categoryId,
                                          @Valid @RequestBody CategoryUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CATEGORY_UPDATE);

        return Result.success(categoryService.updateCategory(categoryId, request));
    }

    /**
     * 删除分类。
     * 权限码：
     * category:delete
     *
     * @param categoryId 分类 ID
     * @return 是否成功
     */
    @DeleteMapping("/{categoryId}")
    public Result<Boolean> deleteCategory(@PathVariable @Positive(message = "分类ID必须大于0") Long categoryId) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CATEGORY_DELETE);

        return Result.success(categoryService.deleteCategory(categoryId));
    }

    /**
     * 启用或禁用分类。
     * 权限码：
     * category:status
     *
     * @param categoryId 分类 ID
     * @param request 状态请求
     * @return 是否成功
     */
    @PatchMapping("/{categoryId}/status")
    public Result<Boolean> updateCategoryStatus(
            @PathVariable @Positive(message = "分类ID必须大于0") Long categoryId,
            @Valid @RequestBody CategoryStatusUpdateRequest request) {
        StpKit.ADMIN.checkLogin();
        StpKit.ADMIN.checkPermission(PermissionCodeConstant.Admin.CATEGORY_STATUS);

        return Result.success(categoryService.updateCategoryStatus(categoryId, request));
    }
}