package com.campus.runner.modules.organization.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.config.OrganizationProperties;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.organization.dto.CampusUpdateRequest;
import com.campus.runner.modules.organization.dto.SchoolUpdateRequest;
import com.campus.runner.modules.organization.entity.CampusInfo;
import com.campus.runner.modules.organization.entity.SchoolInfo;
import com.campus.runner.modules.organization.mapper.CampusInfoMapper;
import com.campus.runner.modules.organization.mapper.SchoolInfoMapper;
import com.campus.runner.modules.organization.service.OrganizationService;
import com.campus.runner.modules.organization.vo.CampusCurrentVO;
import com.campus.runner.modules.organization.vo.CampusVO;
import com.campus.runner.modules.organization.vo.SchoolVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 学校校区业务实现。
 *
 * 技术点：
 * 1. MyBatis-Plus LambdaQueryWrapper：类型安全查询。
 * 2. Sa-Token：从 StpKit.ADMIN 获取当前后台管理员。
 * 3. @Transactional：修改学校、校区时开启事务。
 * 4. 数据权限：普通管理员按 admin_user.school_id / campus_id 限制数据范围。
 */
@Service
@RequiredArgsConstructor
public class OrganizationServiceImpl implements OrganizationService {

    /**
     * 启用状态。
     */
    private static final Integer STATUS_ENABLED = 1;

    /**
     * 禁用状态。
     */
    private static final Integer STATUS_DISABLED = 0;

    /**
     * 超级管理员标识。
     */
    private static final Integer SUPER_ADMIN_FLAG = 1;

    /**
     * 后台管理员正常状态。
     */
    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private final SchoolInfoMapper schoolInfoMapper;
    private final CampusInfoMapper campusInfoMapper;
    private final AdminUserMapper adminUserMapper;
    private final OrganizationProperties organizationProperties;

    /**
     * 查询当前学校和校区。
     *
     * 接口文档 security = []，所以该接口不依赖登录态。
     *
     * 规则：
     * 1. 优先读取配置 campus-runner.organization.default-school-id/default-campus-id。
     * 2. 默认学校必须存在且启用。
     * 3. 默认校区必须存在、启用且属于默认学校。
     */
    @Override
    public CampusCurrentVO getCurrentCampus() {
        SchoolInfo school = getDefaultEnabledSchool();
        CampusInfo campus = getDefaultEnabledCampus(school.getId());

        CampusCurrentVO vo = new CampusCurrentVO();
        vo.setSchoolId(school.getId());
        vo.setSchoolName(school.getSchoolName());
        vo.setCampusId(campus.getId());
        vo.setCampusName(campus.getCampusName());
        return vo;
    }

    /**
     * 后台查询学校列表。
     *
     * 数据权限：
     * 1. 超级管理员看全部学校。
     * 2. 普通管理员只能看自己的 schoolId。
     */
    @Override
    public List<SchoolVO> listSchools() {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        LambdaQueryWrapper<SchoolInfo> queryWrapper = new LambdaQueryWrapper<>();

        if (!isSuperAdmin(currentAdmin)) {
            if (currentAdmin.getSchoolId() == null || currentAdmin.getSchoolId() <= 0) {
                throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定学校，无法查询学校列表");
            }
            queryWrapper.eq(SchoolInfo::getId, currentAdmin.getSchoolId());
        }

        queryWrapper.orderByAsc(SchoolInfo::getId);

        return schoolInfoMapper.selectList(queryWrapper)
                .stream()
                .map(this::toSchoolVO)
                .toList();
    }

    /**
     * 修改学校信息。
     *
     * 只更新接口文档允许的字段：
     * 1. schoolName
     * 2. province
     * 3. city
     * 4. addressDetail
     * 5. schoolStatus
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateSchool(Long schoolId, SchoolUpdateRequest request) {
        validateId(schoolId, "学校ID不合法");
        validateSchoolUpdateRequest(request);

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        SchoolInfo existing = schoolInfoMapper.selectById(schoolId);
        if (existing == null || isDeleted(existing.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "学校不存在");
        }

        checkSchoolDataPermission(currentAdmin, schoolId);

        SchoolInfo updateEntity = new SchoolInfo();
        updateEntity.setId(schoolId);

        if (request.getSchoolName() != null) {
            updateEntity.setSchoolName(trimRequiredText(request.getSchoolName(), "学校名称不能为空"));
        }

        if (request.getProvince() != null) {
            updateEntity.setProvince(trimNullableText(request.getProvince()));
        }

        if (request.getCity() != null) {
            updateEntity.setCity(trimNullableText(request.getCity()));
        }

        if (request.getAddressDetail() != null) {
            updateEntity.setAddressDetail(trimNullableText(request.getAddressDetail()));
        }

        if (request.getSchoolStatus() != null) {
            validateStatus(request.getSchoolStatus(), "学校状态只能是 0 或 1");
            updateEntity.setSchoolStatus(request.getSchoolStatus());
        }

        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());

        return schoolInfoMapper.updateById(updateEntity) == 1;
    }

    /**
     * 后台查询校区列表。
     *
     * 数据权限：
     * 1. 超级管理员看全部校区。
     * 2. 普通管理员只能看自己的 schoolId 下的数据。
     * 3. 如果普通管理员绑定了 campusId，则进一步限制到自己的 campusId。
     */
    @Override
    public List<CampusVO> listCampuses() {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        LambdaQueryWrapper<CampusInfo> queryWrapper = new LambdaQueryWrapper<>();

        if (!isSuperAdmin(currentAdmin)) {
            if (currentAdmin.getSchoolId() == null || currentAdmin.getSchoolId() <= 0) {
                throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员未绑定学校，无法查询校区列表");
            }

            queryWrapper.eq(CampusInfo::getSchoolId, currentAdmin.getSchoolId());

            if (currentAdmin.getCampusId() != null && currentAdmin.getCampusId() > 0) {
                queryWrapper.eq(CampusInfo::getId, currentAdmin.getCampusId());
            }
        }

        queryWrapper.orderByAsc(CampusInfo::getSchoolId);
        queryWrapper.orderByAsc(CampusInfo::getId);

        return campusInfoMapper.selectList(queryWrapper)
                .stream()
                .map(this::toCampusVO)
                .toList();
    }

    /**
     * 修改校区信息。
     *
     * 只更新接口文档允许的字段：
     * 1. campusName
     * 2. addressDetail
     * 3. campusStatus
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateCampus(Long campusId, CampusUpdateRequest request) {
        validateId(campusId, "校区ID不合法");
        validateCampusUpdateRequest(request);

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        CampusInfo existing = campusInfoMapper.selectById(campusId);
        if (existing == null || isDeleted(existing.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "校区不存在");
        }

        checkCampusDataPermission(currentAdmin, existing);

        CampusInfo updateEntity = new CampusInfo();
        updateEntity.setId(campusId);

        if (request.getCampusName() != null) {
            updateEntity.setCampusName(trimRequiredText(request.getCampusName(), "校区名称不能为空"));
        }

        if (request.getAddressDetail() != null) {
            updateEntity.setAddressDetail(trimNullableText(request.getAddressDetail()));
        }

        if (request.getCampusStatus() != null) {
            validateStatus(request.getCampusStatus(), "校区状态只能是 0 或 1");
            updateEntity.setCampusStatus(request.getCampusStatus());
        }

        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());

        return campusInfoMapper.updateById(updateEntity) == 1;
    }

    private SchoolInfo getDefaultEnabledSchool() {
        Long defaultSchoolId = organizationProperties.getDefaultSchoolId();

        if (defaultSchoolId == null || defaultSchoolId <= 0) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "默认学校配置不合法");
        }

        SchoolInfo school = schoolInfoMapper.selectById(defaultSchoolId);
        if (school == null || isDeleted(school.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "默认学校不存在");
        }

        if (!STATUS_ENABLED.equals(school.getSchoolStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "默认学校已禁用");
        }

        return school;
    }

    private CampusInfo getDefaultEnabledCampus(Long schoolId) {
        Long defaultCampusId = organizationProperties.getDefaultCampusId();

        if (defaultCampusId == null || defaultCampusId <= 0) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "默认校区配置不合法");
        }

        CampusInfo campus = campusInfoMapper.selectById(defaultCampusId);
        if (campus == null || isDeleted(campus.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "默认校区不存在");
        }

        if (!schoolId.equals(campus.getSchoolId())) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "默认校区不属于默认学校");
        }

        if (!STATUS_ENABLED.equals(campus.getCampusStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "默认校区已禁用");
        }

        return campus;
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

    private void checkSchoolDataPermission(AdminUser currentAdmin, Long schoolId) {
        if (isSuperAdmin(currentAdmin)) {
            return;
        }

        if (!schoolId.equals(currentAdmin.getSchoolId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该学校");
        }
    }

    private void checkCampusDataPermission(AdminUser currentAdmin, CampusInfo campusInfo) {
        if (isSuperAdmin(currentAdmin)) {
            return;
        }

        if (currentAdmin.getSchoolId() == null || !currentAdmin.getSchoolId().equals(campusInfo.getSchoolId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该校区");
        }

        if (currentAdmin.getCampusId() != null
                && currentAdmin.getCampusId() > 0
                && !currentAdmin.getCampusId().equals(campusInfo.getId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该校区");
        }
    }

    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null && SUPER_ADMIN_FLAG.equals(adminUser.getSuperAdminFlag());
    }

    private void validateSchoolUpdateRequest(SchoolUpdateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        if (request.getSchoolName() == null
                && request.getProvince() == null
                && request.getCity() == null
                && request.getAddressDetail() == null
                && request.getSchoolStatus() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    private void validateCampusUpdateRequest(CampusUpdateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        if (request.getCampusName() == null
                && request.getAddressDetail() == null
                && request.getCampusStatus() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    private void validateId(Long id, String message) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
    }

    private void validateStatus(Integer status, String message) {
        if (!STATUS_DISABLED.equals(status) && !STATUS_ENABLED.equals(status)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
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

    private SchoolVO toSchoolVO(SchoolInfo schoolInfo) {
        SchoolVO vo = new SchoolVO();
        vo.setSchoolId(schoolInfo.getId());
        vo.setSchoolCode(schoolInfo.getSchoolCode());
        vo.setSchoolName(schoolInfo.getSchoolName());
        vo.setSchoolStatus(schoolInfo.getSchoolStatus());
        return vo;
    }

    private CampusVO toCampusVO(CampusInfo campusInfo) {
        CampusVO vo = new CampusVO();
        vo.setCampusId(campusInfo.getId());
        vo.setSchoolId(campusInfo.getSchoolId());
        vo.setCampusCode(campusInfo.getCampusCode());
        vo.setCampusName(campusInfo.getCampusName());
        vo.setCampusStatus(campusInfo.getCampusStatus());
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }
}