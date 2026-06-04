package com.campus.runner.modules.category.service;

import com.campus.runner.modules.category.dto.CategoryCreateRequest;
import com.campus.runner.modules.category.dto.CategoryQueryDTO;
import com.campus.runner.modules.category.dto.CategoryStatusUpdateRequest;
import com.campus.runner.modules.category.dto.CategoryUpdateRequest;
import com.campus.runner.modules.category.vo.AdminCategoryVO;
import com.campus.runner.modules.category.vo.AppCategoryVO;

import java.util.List;

/**
 * @author cjy
 * 跑腿订单分类业务接口。
 */
public interface CategoryService {

    /**
     * 小程序查询启用分类列表。
     *
     * @return 启用分类列表
     */
    List<AppCategoryVO> listAppEnabledCategories();

    /**
     * 后台查询分类列表。
     *
     * @param queryDTO 查询条件
     * @return 分类列表
     */
    List<AdminCategoryVO> listAdminCategories(CategoryQueryDTO queryDTO);

    /**
     * 后台新增分类。
     *
     * @param request 新增请求
     * @return 是否成功
     */
    Boolean createCategory(CategoryCreateRequest request);

    /**
     * 后台修改分类。
     *
     * @param categoryId 分类 ID
     * @param request 修改请求
     * @return 是否成功
     */
    Boolean updateCategory(Long categoryId, CategoryUpdateRequest request);

    /**
     * 后台删除分类。
     *
     * @param categoryId 分类 ID
     * @return 是否成功
     */
    Boolean deleteCategory(Long categoryId);

    /**
     * 后台修改分类状态。
     *
     * @param categoryId 分类 ID
     * @param request 状态请求
     * @return 是否成功
     */
    Boolean updateCategoryStatus(Long categoryId, CategoryStatusUpdateRequest request);
}