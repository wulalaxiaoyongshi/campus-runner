package com.campus.runner.modules.location.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.config.OrganizationProperties;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.location.dto.LocationCreateRequest;
import com.campus.runner.modules.location.dto.LocationQueryDTO;
import com.campus.runner.modules.location.dto.LocationStatusUpdateRequest;
import com.campus.runner.modules.location.dto.LocationUpdateRequest;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.enums.LocationStatusEnum;
import com.campus.runner.modules.location.enums.LocationTypeEnum;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.location.service.LocationService;
import com.campus.runner.modules.location.vo.AdminLocationVO;
import com.campus.runner.modules.location.vo.AppLocationVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * 校园地点业务实现。
 * 技术点：
 * 1. MyBatis-Plus LambdaQueryWrapper：类型安全查询。
 * 2. MyBatis-Plus LambdaUpdateWrapper：支持把字段显式更新为 null。
 * 3. Sa-Token：获取当前后台管理员。
 * 4. @Transactional：写操作使用事务。
 * 5. 数据权限：普通管理员只能操作自己学校、校区的数据。
 * 6. 逻辑删除：删除接口使用 MyBatis-Plus deleteById。
 */
@Service
@RequiredArgsConstructor
public class LocationServiceImpl implements LocationService {

    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long ROOT_PARENT_ID = 0L;
    private static final Long NOT_DELETED = 0L;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final CampusLocationDictMapper locationMapper;
    private final AdminUserMapper adminUserMapper;
    private final OrganizationProperties organizationProperties;

    /**
     * 小程序查询启用地点字典。*
     * 规则：
     * 1. 小程序只返回启用地点。
     * 2. 使用系统默认 schoolId/campusId。
     * 3. 按 parentId、sortNo、id 排序。
     * 4. 不强制登录。
     */
    @Override
    public List<AppLocationVO> listAppEnabledLocations() {
        Long schoolId = organizationProperties.getDefaultSchoolId();
        Long campusId = organizationProperties.getDefaultCampusId();

        validateId(schoolId, "默认学校ID配置不合法");
        validateId(campusId, "默认校区ID配置不合法");

        LambdaQueryWrapper<CampusLocationDict> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(CampusLocationDict::getSchoolId, schoolId);
        queryWrapper.eq(CampusLocationDict::getCampusId, campusId);
        queryWrapper.eq(CampusLocationDict::getLocationStatus, LocationStatusEnum.ENABLED.getCode());
        queryWrapper.orderByAsc(CampusLocationDict::getParentId);
        queryWrapper.orderByAsc(CampusLocationDict::getSortNo);
        queryWrapper.orderByAsc(CampusLocationDict::getId);

        return locationMapper.selectList(queryWrapper)
                .stream()
                .map(this::toAppLocationVO)
                .toList();
    }

    /**
     * 后台查询地点列表。*
     * 数据权限：
     * 1. 超级管理员可查全部。
     * 2. 普通管理员只能查自己的 schoolId/campusId。
     */
    @Override
    public List<AdminLocationVO> listAdminLocations(LocationQueryDTO queryDTO) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            queryDTO = new LocationQueryDTO();
        }

        LambdaQueryWrapper<CampusLocationDict> queryWrapper = new LambdaQueryWrapper<>();

        if (isSuperAdmin(currentAdmin)) {
            if (queryDTO.getSchoolId() != null) {
                queryWrapper.eq(CampusLocationDict::getSchoolId, queryDTO.getSchoolId());
            }

            if (queryDTO.getCampusId() != null) {
                queryWrapper.eq(CampusLocationDict::getCampusId, queryDTO.getCampusId());
            }
        } else {
            checkAdminSchoolCampusBound(currentAdmin);
            queryWrapper.eq(CampusLocationDict::getSchoolId, currentAdmin.getSchoolId());
            queryWrapper.eq(CampusLocationDict::getCampusId, currentAdmin.getCampusId());
        }

        if (StringUtils.hasText(queryDTO.getLocationName())) {
            queryWrapper.like(CampusLocationDict::getLocationName, queryDTO.getLocationName().trim());
        }

        if (queryDTO.getLocationType() != null) {
            validateLocationType(queryDTO.getLocationType());
            queryWrapper.eq(CampusLocationDict::getLocationType, queryDTO.getLocationType());
        }

        if (queryDTO.getLocationStatus() != null) {
            validateLocationStatus(queryDTO.getLocationStatus());
            queryWrapper.eq(CampusLocationDict::getLocationStatus, queryDTO.getLocationStatus());
        }

        if (queryDTO.getParentId() != null) {
            queryWrapper.eq(CampusLocationDict::getParentId, queryDTO.getParentId());
        }

        queryWrapper.orderByAsc(CampusLocationDict::getSchoolId);
        queryWrapper.orderByAsc(CampusLocationDict::getCampusId);
        queryWrapper.orderByAsc(CampusLocationDict::getParentId);
        queryWrapper.orderByAsc(CampusLocationDict::getSortNo);
        queryWrapper.orderByAsc(CampusLocationDict::getId);

        return locationMapper.selectList(queryWrapper)
                .stream()
                .map(this::toAdminLocationVO)
                .toList();
    }

    /**
     * 新增地点。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean createLocation(LocationCreateRequest request) {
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

        String locationCode = normalizeLocationCode(request.getLocationCode());
        String locationName = trimRequiredText(request.getLocationName(), "地点名称不能为空");

        validateLocationType(request.getLocationType());
        validateLocationStatus(request.getLocationStatus());
        validateParentLocation(schoolId, campusId, request.getParentId(), null);

        LocalTime openTime = parseNullableTime(request.getOpenTime(), "开放时间");
        LocalTime closeTime = parseNullableTime(request.getCloseTime(), "关闭时间");
        validateTimeRange(openTime, closeTime);

        checkLocationCodeNotExists(schoolId, campusId, locationCode);

        LocalDateTime now = LocalDateTime.now();

        CampusLocationDict location = new CampusLocationDict();
        location.setSchoolId(schoolId);
        location.setCampusId(campusId);
        location.setLocationCode(locationCode);
        location.setLocationName(locationName);
        location.setLocationType(request.getLocationType());
        location.setParentId(request.getParentId() == null ? ROOT_PARENT_ID : request.getParentId());
        location.setAddressDetail(trimNullableText(request.getAddressDetail()));
        location.setOpenTime(openTime);
        location.setCloseTime(closeTime);
        location.setLocationStatus(request.getLocationStatus());
        location.setSortNo(request.getSortNo());
        location.setRemark(trimNullableText(request.getRemark()));
        location.setCreateTime(now);
        location.setUpdateTime(now);
        location.setCreateUser(currentAdmin.getId());
        location.setUpdateUser(currentAdmin.getId());
        location.setDeleted(NOT_DELETED);

        return locationMapper.insert(location) == 1;
    }

    /**
     * 修改地点。*
     * 注意：
     * 1. 不允许修改 schoolId/campusId。
     * 2. 不允许修改 locationCode。
     * 3. 使用 LambdaUpdateWrapper，支持把地址、时间、备注清空。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateLocation(Long locationId, LocationUpdateRequest request) {
        validateId(locationId, "地点ID不合法");

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        validateUpdateRequestNotEmpty(request);

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        CampusLocationDict existing = getExistingLocation(locationId);
        checkLocationDataPermission(currentAdmin, existing);

        if (request.getLocationType() != null) {
            validateLocationType(request.getLocationType());
        }

        if (request.getLocationStatus() != null) {
            validateLocationStatus(request.getLocationStatus());
        }

        if (request.getParentId() != null) {
            validateParentLocation(existing.getSchoolId(), existing.getCampusId(), request.getParentId(), locationId);
        }

        LocalTime finalOpenTime = existing.getOpenTime();
        LocalTime finalCloseTime = existing.getCloseTime();

        if (request.getOpenTime() != null) {
            finalOpenTime = parseNullableTime(request.getOpenTime(), "开放时间");
        }

        if (request.getCloseTime() != null) {
            finalCloseTime = parseNullableTime(request.getCloseTime(), "关闭时间");
        }

        validateTimeRange(finalOpenTime, finalCloseTime);

        LambdaUpdateWrapper<CampusLocationDict> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(CampusLocationDict::getId, locationId);

        if (request.getLocationName() != null) {
            updateWrapper.set(CampusLocationDict::getLocationName,
                    trimRequiredText(request.getLocationName(), "地点名称不能为空"));
        }

        if (request.getLocationType() != null) {
            updateWrapper.set(CampusLocationDict::getLocationType, request.getLocationType());
        }

        if (request.getParentId() != null) {
            updateWrapper.set(CampusLocationDict::getParentId, request.getParentId());
        }

        if (request.getAddressDetail() != null) {
            updateWrapper.set(CampusLocationDict::getAddressDetail, trimNullableText(request.getAddressDetail()));
        }

        if (request.getOpenTime() != null) {
            updateWrapper.set(CampusLocationDict::getOpenTime, finalOpenTime);
        }

        if (request.getCloseTime() != null) {
            updateWrapper.set(CampusLocationDict::getCloseTime, finalCloseTime);
        }

        if (request.getLocationStatus() != null) {
            updateWrapper.set(CampusLocationDict::getLocationStatus, request.getLocationStatus());
        }

        if (request.getSortNo() != null) {
            updateWrapper.set(CampusLocationDict::getSortNo, request.getSortNo());
        }

        if (request.getRemark() != null) {
            updateWrapper.set(CampusLocationDict::getRemark, trimNullableText(request.getRemark()));
        }

        updateWrapper.set(CampusLocationDict::getUpdateUser, currentAdmin.getId());
        updateWrapper.set(CampusLocationDict::getUpdateTime, LocalDateTime.now());

        return locationMapper.update(null, updateWrapper) == 1;
    }

    /**
     * 删除地点。*
     * 当前订单模块没有代码，因此第一版不做订单占用校验。
     *
     * 企业级保护：
     * 1. 如果地点下面还有子地点，不允许删除。
     * 2. 后续订单模块完成后，要增加订单占用校验。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteLocation(Long locationId) {
        validateId(locationId, "地点ID不合法");

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        CampusLocationDict existing = getExistingLocation(locationId);
        checkLocationDataPermission(currentAdmin, existing);

        assertNoChildren(locationId);

        CampusLocationDict updateEntity = new CampusLocationDict();
        updateEntity.setId(locationId);
        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());
        locationMapper.updateById(updateEntity);

        return locationMapper.deleteById(locationId) == 1;
    }

    /**
     * 修改地点状态。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateLocationStatus(Long locationId, LocationStatusUpdateRequest request) {
        validateId(locationId, "地点ID不合法");

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        validateLocationStatus(request.getLocationStatus());

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        CampusLocationDict existing = getExistingLocation(locationId);
        checkLocationDataPermission(currentAdmin, existing);

        CampusLocationDict updateEntity = new CampusLocationDict();
        updateEntity.setId(locationId);
        updateEntity.setLocationStatus(request.getLocationStatus());
        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(LocalDateTime.now());

        return locationMapper.updateById(updateEntity) == 1;
    }

    private CampusLocationDict getExistingLocation(Long locationId) {
        CampusLocationDict location = locationMapper.selectById(locationId);

        if (location == null || isDeleted(location.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "地点不存在");
        }

        return location;
    }

    private void checkLocationCodeNotExists(Long schoolId, Long campusId, String locationCode) {
        LambdaQueryWrapper<CampusLocationDict> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(CampusLocationDict::getSchoolId, schoolId);
        queryWrapper.eq(CampusLocationDict::getCampusId, campusId);
        queryWrapper.eq(CampusLocationDict::getLocationCode, locationCode);
        queryWrapper.eq(CampusLocationDict::getDeleted, NOT_DELETED);
        queryWrapper.last("LIMIT 1");

        CampusLocationDict existing = locationMapper.selectOne(queryWrapper);

        if (existing != null) {
            throw new BusinessException(ErrorCodeEnum.DATA_EXISTS, "地点编码已存在");
        }
    }

    private void validateParentLocation(Long schoolId, Long campusId, Long parentId, Long currentLocationId) {
        Long safeParentId = parentId == null ? ROOT_PARENT_ID : parentId;

        if (ROOT_PARENT_ID.equals(safeParentId)) {
            return;
        }

        if (safeParentId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "父级地点ID不合法");
        }

        if (currentLocationId != null && currentLocationId.equals(safeParentId)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "父级地点不能是自己");
        }

        CampusLocationDict parent = getExistingLocation(safeParentId);

        if (!schoolId.equals(parent.getSchoolId()) || !campusId.equals(parent.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "父级地点必须属于同一学校和校区");
        }

        if (currentLocationId != null && isDescendant(parent.getId(), currentLocationId)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "父级地点不能是当前地点的子级");
        }
    }

    /**
     * 判断 candidateParentId 是否是 currentLocationId 的子孙节点。*
     * 用于防止形成环：
     * A 的父级改成 B，而 B 本来是 A 的子级。
     */
    private boolean isDescendant(Long candidateParentId, Long currentLocationId) {
        Long currentParentId = candidateParentId;

        while (currentParentId != null && !ROOT_PARENT_ID.equals(currentParentId)) {
            CampusLocationDict node = locationMapper.selectById(currentParentId);

            if (node == null || isDeleted(node.getDeleted())) {
                return false;
            }

            if (currentLocationId.equals(node.getId())) {
                return true;
            }

            currentParentId = node.getParentId();
        }

        return false;
    }

    private void assertNoChildren(Long locationId) {
        LambdaQueryWrapper<CampusLocationDict> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(CampusLocationDict::getParentId, locationId);
        queryWrapper.eq(CampusLocationDict::getDeleted, NOT_DELETED);

        Long count = locationMapper.selectCount(queryWrapper);

        if (count != null && count > 0) {
            throw new BusinessException(ErrorCodeEnum.DATA_EXISTS, "该地点下存在子地点，不能删除");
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

    private void checkLocationDataPermission(AdminUser currentAdmin, CampusLocationDict location) {
        if (isSuperAdmin(currentAdmin)) {
            return;
        }

        checkAdminSchoolCampusBound(currentAdmin);

        if (!currentAdmin.getSchoolId().equals(location.getSchoolId())
                || !currentAdmin.getCampusId().equals(location.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限操作该地点");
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

    private void validateId(Long id, String message) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
    }

    private void validateLocationType(Integer locationType) {
        if (!LocationTypeEnum.isValid(locationType)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "地点类型只能是 1 到 5");
        }
    }

    private void validateLocationStatus(Integer locationStatus) {
        if (!LocationStatusEnum.isValid(locationStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "地点状态只能是 0 或 1");
        }
    }

    private void validateTimeRange(LocalTime openTime, LocalTime closeTime) {
        if (openTime == null || closeTime == null) {
            return;
        }

        if (!openTime.isBefore(closeTime)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "开放时间必须早于关闭时间");
        }
    }

    private void validateUpdateRequestNotEmpty(LocationUpdateRequest request) {
        if (request.getLocationName() == null
                && request.getLocationType() == null
                && request.getParentId() == null
                && request.getAddressDetail() == null
                && request.getOpenTime() == null
                && request.getCloseTime() == null
                && request.getLocationStatus() == null
                && request.getSortNo() == null
                && request.getRemark() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    private String normalizeLocationCode(String locationCode) {
        if (!StringUtils.hasText(locationCode)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "地点编码不能为空");
        }

        return locationCode.trim().toUpperCase(Locale.ROOT);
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

    private LocalTime parseNullableTime(String value, String fieldName) {
        if (value == null) {
            return null;
        }

        if (!StringUtils.hasText(value)) {
            return null;
        }

        String text = value.trim();

        if (text.length() == 5) {
            text = text + ":00";
        }

        try {
            return LocalTime.parse(text, TIME_FORMATTER);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, fieldName + "格式必须为 HH:mm 或 HH:mm:ss");
        }
    }

    private String formatTime(LocalTime time) {
        if (time == null) {
            return null;
        }

        return time.format(TIME_FORMATTER);
    }

    private AppLocationVO toAppLocationVO(CampusLocationDict location) {
        AppLocationVO vo = new AppLocationVO();
        vo.setLocationId(location.getId());
        vo.setLocationCode(location.getLocationCode());
        vo.setLocationName(location.getLocationName());
        vo.setLocationType(location.getLocationType());
        vo.setParentId(location.getParentId());
        vo.setAddressDetail(location.getAddressDetail());
        vo.setOpenTime(formatTime(location.getOpenTime()));
        vo.setCloseTime(formatTime(location.getCloseTime()));
        vo.setSortNo(location.getSortNo());
        return vo;
    }

    private AdminLocationVO toAdminLocationVO(CampusLocationDict location) {
        AdminLocationVO vo = new AdminLocationVO();
        vo.setLocationId(location.getId());
        vo.setSchoolId(location.getSchoolId());
        vo.setCampusId(location.getCampusId());
        vo.setLocationCode(location.getLocationCode());
        vo.setLocationName(location.getLocationName());
        vo.setLocationType(location.getLocationType());
        vo.setParentId(location.getParentId());
        vo.setAddressDetail(location.getAddressDetail());
        vo.setOpenTime(formatTime(location.getOpenTime()));
        vo.setCloseTime(formatTime(location.getCloseTime()));
        vo.setLocationStatus(location.getLocationStatus());
        vo.setSortNo(location.getSortNo());
        vo.setRemark(location.getRemark());
        vo.setCreateTime(location.getCreateTime());
        vo.setUpdateTime(location.getUpdateTime());
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}