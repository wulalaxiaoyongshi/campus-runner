package com.campus.runner.modules.category.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.config.OrganizationProperties;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.category.dto.CategoryCreateRequest;
import com.campus.runner.modules.category.dto.CategoryQueryDTO;
import com.campus.runner.modules.category.dto.CategoryStatusUpdateRequest;
import com.campus.runner.modules.category.dto.CategoryUpdateRequest;
import com.campus.runner.modules.category.entity.Category;
import com.campus.runner.modules.category.enums.CategoryStatusEnum;
import com.campus.runner.modules.category.mapper.CategoryMapper;
import com.campus.runner.modules.category.service.CategoryService;
import com.campus.runner.modules.category.vo.AdminCategoryVO;
import com.campus.runner.modules.category.vo.AppCategoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * 跑腿订单分类业务实现。
 * 技术点：
 * 1. MyBatis-Plus LambdaQueryWrapper：类型安全查询。
 * 2. Sa-Token：获取当前后台管理员。
 * 3. @Transactional：写操作使用事务。
 * 4. 数据权限：普通管理员只能操作自己学校、校区的数据。
 * 5. 逻辑删除：删除接口使用 MyBatis-Plus deleteById。
 */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long NOT_DELETED = 0L;

    private final CategoryMapper categoryMapper;
    private final AdminUserMapper adminUserMapper;
    private final OrganizationProperties organizationProperties;

    /**
     * 小程序查询启用分类。
     *
     * 规则：
     * 1. 小程序端只展示启用分类。
     * 2. 使用系统默认 schoolId/campusId。
     * 3. 按 sortNo ASC、id ASC 排序。
     * 4. 不需要登录。
     */
    @Override
    public List<AppCategoryVO> listAppEnabledCategories() {
        Long schoolId = organizationProperties.getDefaultSchoolId();
        Long campusId = organizationProperties.getDefaultCampusId();

        validateDefaultSchoolCampus(schoolId, campusId);

        LambdaQueryWrapper<Category> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Category::getSchoolId, schoolId);
        queryWrapper.eq(Category::getCampusId, campusId);
        queryWrapper.eq(Category::getCategoryStatus, CategoryStatusEnum.ENABLED.getCode());
        queryWrapper.orderByAsc(Category::getSortNo);
        queryWrapper.orderByAsc(Category::getId);

        return categoryMapper.selectList(queryWrapper)
                .stream()
                .map(this::toAppCategoryVO)
                .toList();
    }

    /**
     * 后台查询分类列表。
     *
     * 数据权限：
     * 1. 超级管理员可查全部。
     * 2. 普通管理员只能查自己的 schoolId/campusId。
     */
    @Override
    public List<AdminCategoryVO> listAdminCategories(CategoryQueryDTO queryDTO) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        LambdaQueryWrapper<Category> queryWrapper = new LambdaQueryWrapper<>();

        if (queryDTO == null) {
            queryDTO = new CategoryQueryDTO();
        }

        if (isSuperAdmin(currentAdmin)) {
            if (queryDTO.getSchoolId() != null) {
                queryWrapper.eq(Category::getSchoolId, queryDTO.getSchoolId());
            }

            if (queryDTO.getCampusId() != null) {
                queryWrapper.eq(Category::getCampusId, queryDTO.getCampusId());
            }
        } else {
            checkAdminSchoolCampusBound(currentAdmin);

            queryWrapper.eq(Category::getSchoolId, currentAdmin.getSchoolId());
            queryWrapper.eq(Category::getCampusId, currentAdmin.getCampusId());
        }

        if (StringUtils.hasText(queryDTO.getCategoryName())) {
            queryWrapper.like(Category::getCategoryName, queryDTO.getCategoryName().trim());
        }

        if (queryDTO.getCategoryStatus() != null) {
            validateStatus(queryDTO.getCategoryStatus());
            queryWrapper.eq(Category::getCategoryStatus, queryDTO.getCategoryStatus());
        }

        queryWrapper.orderByAsc(Category::getSchoolId);
        queryWrapper.orderByAsc(Category::getCampusId);
        queryWrapper.orderByAsc(Category::getSortNo);
        queryWrapper.orderByAsc(Category::getId);

        return categoryMapper.selectList(queryWrapper)
                .stream()
                .map(this::toAdminCategoryVO)
                .toList();
    }

    /**
     * 后台新增分类。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createCategory(CategoryCreateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Long schoolId;
        Long campusId;

        if (isSuperAdmin(currentAdmin)) {
            schoolId = request.getSchoolId() != null ? request.getSchoolId() : organizationProperties.getDefaultSchoolId();
            campusId = request.getCampusId() != null ? request.getCampusId() : organizationProperties.getDefaultCampusId();
        } else {
            checkAdminSchoolCampusBound(currentAdmin);
            schoolId = currentAdmin.getSchoolId();
            campusId = currentAdmin.getCampusId();
        }

        validateId(schoolId, "学校ID不合法");
        validateId(campusId, "校区ID不合法");

        String categoryCode = normalizeCategoryCode(request.getCategoryCode());
        String categoryName = trimRequiredText(request.getCategoryName(), "分类名称不能为空");

        validateStatus(request.getCategoryStatus());
        validateFeeRange(request.getMinFee(), request.getMaxFee());

        checkCategoryCodeNotExists(schoolId, campusId, categoryCode);

        LocalDateTime now = LocalDateTime.now();

        Category category = new Category();
        category.setSchoolId(schoolId);
        category.setCampusId(campusId);
        category.setCategoryCode(categoryCode);
        category.setCategoryName(categoryName);
        category.setCategoryIcon(trimNullableText(request.getCategoryIcon()));
        category.setMinFee(request.getMinFee());
        category.setMaxFee(request.getMaxFee());
        category.setCategoryStatus(request.getCategoryStatus());
        category.setSortNo(request.getSortNo());
        category.setDescription(trimNullableText(request.getDescription()));
        category.setCreateTime(now);
        category.setUpdateTime(now);
        category.setCreateUser(currentAdmin.getId());
        category.setUpdateUser(currentAdmin.getId());
        category.setDeleted(NOT_DELETED);

        return categoryMapper.insert(category) == 1;
    }

    /**
     * 后台修改分类。
     *
     * 注意：
     * 1. 不允许修改 categoryCode。
     * 2. 不允许修改 schoolId/campusId。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateCategory(Long categoryId, CategoryUpdateRequest request) {
        validateId(categoryId, "分类ID不合法");

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        validateUpdateRequestNotEmpty(request);

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Category existing = getExistingCategory(categoryId);
        checkCategoryDataPermission(currentAdmin, existing);

        BigDecimal finalMinFee = request.getMinFee() != null ? request.getMinFee() : existing.getMinFee();
        BigDecimal finalMaxFee = request.getMaxFee() != null ? request.getMaxFee() : existing.getMaxFee();
        validateFeeRange(finalMinFee, finalMaxFee);

        Category updateEntity = new Category();
        updateEntity.setId(categoryId);

        if (request.getCategoryName() != null) {
            updateEntity.setCategoryName(trimRequiredText(request.getCategoryName(), "分类名称不能为空"));
        }

        if (request.getCategoryIcon() != null) {
            updateEntity.setCategoryIcon(trimNullableText(request.getCategoryIcon()));
        }

        if (request.getMinFee() != null) {
            updateEntity.setMinFee(request.getMinFee());
        }

        if (request.getMaxFee() != null) {
            updateEntity.setMaxFee(request.getMaxFee());
        }

        if (request.getCategoryStatus() != null) {
            validateStatus(request.getCategoryStatus());
            updateEntity.setCategoryStatus(request.getCategoryStatus());
        }

        if (request.getSortNo() != null) {
            updateEntity.setSortNo(request.getSortNo());
        }

        if (request.getDescription() != null) {
            updateEntity.setDescription(trimNullableText(request.getDescription()));
        }

        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());

        return categoryMapper.updateById(updateEntity) == 1;
    }

    /**
     * 后台删除分类。
     *
     * 当前订单模块未完成，所以第一版只做逻辑删除。
     *
     * 后续订单模块完成后，应增加：
     * 1. 查询是否存在未完成订单引用该分类。
     * 2. 如果存在，则不允许删除，只允许禁用。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteCategory(Long categoryId) {
        validateId(categoryId, "分类ID不合法");

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Category existing = getExistingCategory(categoryId);
        checkCategoryDataPermission(currentAdmin, existing);

        return categoryMapper.deleteById(categoryId) == 1;
    }

    /**
     * 后台修改分类状态。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateCategoryStatus(Long categoryId, CategoryStatusUpdateRequest request) {
        validateId(categoryId, "分类ID不合法");

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        validateStatus(request.getCategoryStatus());

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Category existing = getExistingCategory(categoryId);
        checkCategoryDataPermission(currentAdmin, existing);

        Category updateEntity = new Category();
        updateEntity.setId(categoryId);
        updateEntity.setCategoryStatus(request.getCategoryStatus());
        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());

        return categoryMapper.updateById(updateEntity) == 1;
    }

    private Category getExistingCategory(Long categoryId) {
        Category category = categoryMapper.selectById(categoryId);

        if (category == null || isDeleted(category.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "分类不存在");
        }

        return category;
    }

    private void checkCategoryCodeNotExists(Long schoolId, Long campusId, String categoryCode) {
        LambdaQueryWrapper<Category> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Category::getSchoolId, schoolId);
        queryWrapper.eq(Category::getCampusId, campusId);
        queryWrapper.eq(Category::getCategoryCode, categoryCode);
        queryWrapper.eq(Category::getDeleted, NOT_DELETED);
        queryWrapper.last("LIMIT 1");

        Category existing = categoryMapper.selectOne(queryWrapper);

        if (existing != null) {
            throw new BusinessException(ErrorCodeEnum.DATA_EXISTS, "分类编码已存在");
        }
    }

    private AdminUser getCurrentEnabledAdmin() {
        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        Long adminId = Long.valueOf(loginId.toString());

        AdminUser adminUser = adminUserMapper.selectById(adminId);

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!ADMIN_STATUS_ENABLED.equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return adminUser;
    }

    private void checkCategoryDataPermission(AdminUser currentAdmin, Category category) {
        if (isSuperAdmin(currentAdmin)) {
            return;
        }

        checkAdminSchoolCampusBound(currentAdmin);

        if (!currentAdmin.getSchoolId().equals(category.getSchoolId())
                || !currentAdmin.getCampusId().equals(category.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该分类");
        }
    }

    private void checkAdminSchoolCampusBound(AdminUser adminUser) {
        if (adminUser.getSchoolId() == null || adminUser.getSchoolId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定学校");
        }

        if (adminUser.getCampusId() == null || adminUser.getCampusId() <= 0) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定校区");
        }
    }

    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null && SUPER_ADMIN_FLAG.equals(adminUser.getSuperAdminFlag());
    }

    private void validateDefaultSchoolCampus(Long schoolId, Long campusId) {
        validateId(schoolId, "默认学校ID配置不合法");
        validateId(campusId, "默认校区ID配置不合法");
    }

    private void validateId(Long id, String message) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
    }

    private void validateStatus(Integer status) {
        if (!CategoryStatusEnum.isValid(status)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "分类状态只能是 0 或 1");
        }
    }

    private void validateFeeRange(BigDecimal minFee, BigDecimal maxFee) {
        if (minFee == null || maxFee == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "最低费用和最高费用不能为空");
        }

        if (minFee.compareTo(BigDecimal.ZERO) < 0 || maxFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "费用不能小于 0");
        }

        if (minFee.compareTo(maxFee) > 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "最低费用不能大于最高费用");
        }
    }

    private void validateUpdateRequestNotEmpty(CategoryUpdateRequest request) {
        if (request.getCategoryName() == null
                && request.getCategoryIcon() == null
                && request.getMinFee() == null
                && request.getMaxFee() == null
                && request.getCategoryStatus() == null
                && request.getSortNo() == null
                && request.getDescription() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    private String normalizeCategoryCode(String categoryCode) {
        if (!StringUtils.hasText(categoryCode)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "分类编码不能为空");
        }

        return categoryCode.trim().toUpperCase(Locale.ROOT);
    }

    private String trimRequiredText(String value, String emptyMessage) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, emptyMessage);
        }

        return value.trim();
    }

    private String trimNullableText(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private AppCategoryVO toAppCategoryVO(Category category) {
        AppCategoryVO vo = new AppCategoryVO();
        vo.setCategoryId(category.getId());
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setCategoryIcon(category.getCategoryIcon());
        vo.setMinFee(category.getMinFee());
        vo.setMaxFee(category.getMaxFee());
        vo.setSortNo(category.getSortNo());
        vo.setDescription(category.getDescription());
        return vo;
    }

    private AdminCategoryVO toAdminCategoryVO(Category category) {
        AdminCategoryVO vo = new AdminCategoryVO();
        vo.setCategoryId(category.getId());
        vo.setSchoolId(category.getSchoolId());
        vo.setCampusId(category.getCampusId());
        vo.setCategoryCode(category.getCategoryCode());
        vo.setCategoryName(category.getCategoryName());
        vo.setCategoryIcon(category.getCategoryIcon());
        vo.setMinFee(category.getMinFee());
        vo.setMaxFee(category.getMaxFee());
        vo.setCategoryStatus(category.getCategoryStatus());
        vo.setSortNo(category.getSortNo());
        vo.setDescription(category.getDescription());
        vo.setCreateTime(category.getCreateTime());
        vo.setUpdateTime(category.getUpdateTime());
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}