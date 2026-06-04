package com.campus.runner.modules.category.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.category.service.CategoryService;
import com.campus.runner.modules.category.vo.AppCategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author cjy
 * 小程序分类接口。
 * 对应接口：
 * GET /app-api/v1/categories
 * 说明：
 * 1. 小程序端用于展示可用订单分类。
 * 2. 只返回启用分类。
 * 3. 不强制登录。
 */
@RestController
@RequestMapping("/app-api/v1/categories")
@RequiredArgsConstructor
public class AppCategoryController {

    private final CategoryService categoryService;

    /**
     * 查询启用订单分类。
     *
     * @return 启用分类列表
     */
    @GetMapping
    public Result<List<AppCategoryVO>> listEnabledCategories() {
        return Result.success(categoryService.listAppEnabledCategories());
    }
}