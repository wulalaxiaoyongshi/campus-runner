package com.campus.runner.modules.address.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.address.dto.AddressCreateRequest;
import com.campus.runner.modules.address.dto.AddressUpdateRequest;
import com.campus.runner.modules.address.entity.AddressBook;
import com.campus.runner.modules.address.mapper.AddressBookMapper;
import com.campus.runner.modules.address.service.AddressBookService;
import com.campus.runner.modules.address.vo.AddressVO;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 小程序地址簿业务实现。
 *
 * 企业级规则：
 * 1. 只能操作当前登录用户自己的地址。
 * 2. 新增第一个地址自动设为默认地址。
 * 3. 设置默认地址时，同一用户其他地址全部取消默认。
 * 4. 删除默认地址后，自动把最新一条地址设为默认地址。
 * 5. 每个用户最多保存 20 个启用地址。
 */
@Service
@RequiredArgsConstructor
public class AddressBookServiceImpl implements AddressBookService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer USER_STATUS_ENABLED = 1;

    private static final Integer ADDRESS_STATUS_DISABLED = 0;
    private static final Integer ADDRESS_STATUS_ENABLED = 1;

    private static final Integer DEFAULT_FLAG_NO = 0;
    private static final Integer DEFAULT_FLAG_YES = 1;

    private static final Integer LOCATION_STATUS_ENABLED = 1;

    private static final int MAX_ADDRESS_COUNT = 20;

    private final AddressBookMapper addressBookMapper;
    private final CampusLocationDictMapper campusLocationDictMapper;
    private final SysUserMapper sysUserMapper;

    /**
     * 查询我的地址列表。
     */
    @Override
    public List<AddressVO> listMyAddresses() {
        SysUser currentUser = getCurrentEnabledAppUser();

        LambdaQueryWrapper<AddressBook> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AddressBook::getUserId, currentUser.getId());
        queryWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        queryWrapper.orderByDesc(AddressBook::getDefaultFlag);
        queryWrapper.orderByDesc(AddressBook::getUpdateTime);
        queryWrapper.orderByDesc(AddressBook::getId);

        return addressBookMapper.selectList(queryWrapper)
                .stream()
                .map(this::toAddressVO)
                .toList();
    }

    /**
     * 新增地址。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AddressVO createAddress(AddressCreateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        SysUser currentUser = getCurrentEnabledAppUser();

        checkAddressCountLimit(currentUser.getId());

        CampusLocationDict location = getValidLocation(request.getLocationId(), currentUser);

        Integer defaultFlag = normalizeDefaultFlag(request.getDefaultFlag());

        boolean hasAddress = hasEnabledAddress(currentUser.getId());

        /*
         * 第一个地址强制设为默认地址。
         */
        if (!hasAddress) {
            defaultFlag = DEFAULT_FLAG_YES;
        }

        /*
         * 如果新增地址设置为默认，需要先取消其他默认地址。
         */
        if (DEFAULT_FLAG_YES.equals(defaultFlag)) {
            clearOtherDefaultAddresses(currentUser.getId(), null, currentUser.getId());
        }

        LocalDateTime now = LocalDateTime.now();

        AddressBook address = new AddressBook();
        address.setSchoolId(currentUser.getSchoolId());
        address.setCampusId(currentUser.getCampusId());
        address.setUserId(currentUser.getId());
        address.setContactName(trimRequired(request.getContactName(), "联系人姓名不能为空"));
        address.setContactPhone(trimRequired(request.getContactPhone(), "联系人手机号不能为空"));
        address.setLocationId(location.getId());
        address.setLocationName(location.getLocationName());
        address.setAddressDetail(trimRequired(request.getAddressDetail(), "详细地址不能为空"));
        address.setDefaultFlag(defaultFlag);
        address.setAddressStatus(ADDRESS_STATUS_ENABLED);
        address.setCreateTime(now);
        address.setUpdateTime(now);
        address.setCreateUser(currentUser.getId());
        address.setUpdateUser(currentUser.getId());
        address.setDeleted(NOT_DELETED);

        int rows = addressBookMapper.insert(address);

        if (rows != 1 || address.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "新增地址失败");
        }

        return toAddressVO(address);
    }

    /**
     * 修改地址。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AddressVO updateAddress(Long addressId, AddressUpdateRequest request) {
        validateAddressId(addressId);

        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        checkUpdateRequestNotEmpty(request);

        SysUser currentUser = getCurrentEnabledAppUser();

        AddressBook existing = getMyEnabledAddress(addressId, currentUser.getId());

        CampusLocationDict location = null;

        if (request.getLocationId() != null) {
            location = getValidLocation(request.getLocationId(), currentUser);
        }

        if (DEFAULT_FLAG_YES.equals(request.getDefaultFlag())) {
            clearOtherDefaultAddresses(currentUser.getId(), addressId, currentUser.getId());
        }

        LambdaUpdateWrapper<AddressBook> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AddressBook::getId, addressId);
        updateWrapper.eq(AddressBook::getUserId, currentUser.getId());
        updateWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);

        if (request.getContactName() != null) {
            updateWrapper.set(
                    AddressBook::getContactName,
                    trimRequired(request.getContactName(), "联系人姓名不能为空")
            );
        }

        if (request.getContactPhone() != null) {
            updateWrapper.set(
                    AddressBook::getContactPhone,
                    trimRequired(request.getContactPhone(), "联系人手机号不能为空")
            );
        }

        if (location != null) {
            updateWrapper.set(AddressBook::getLocationId, location.getId());
            updateWrapper.set(AddressBook::getLocationName, location.getLocationName());
        }

        if (request.getAddressDetail() != null) {
            updateWrapper.set(
                    AddressBook::getAddressDetail,
                    trimRequired(request.getAddressDetail(), "详细地址不能为空")
            );
        }

        if (request.getDefaultFlag() != null) {
            updateWrapper.set(AddressBook::getDefaultFlag, normalizeDefaultFlag(request.getDefaultFlag()));
        }

        updateWrapper.set(AddressBook::getUpdateUser, currentUser.getId());
        updateWrapper.set(AddressBook::getUpdateTime, LocalDateTime.now());

        int rows = addressBookMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改地址失败");
        }

        /*
         * 如果用户把唯一默认地址改成非默认，系统重新保证至少有一个默认地址。
         */
        ensureOneDefaultAddress(currentUser.getId(), currentUser.getId());

        return toAddressVO(getMyEnabledAddress(existing.getId(), currentUser.getId()));
    }

    /**
     * 删除地址。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteAddress(Long addressId) {
        validateAddressId(addressId);

        SysUser currentUser = getCurrentEnabledAppUser();

        AddressBook existing = getMyEnabledAddress(addressId, currentUser.getId());

        /*
         * 先写 update_user/update_time，再执行逻辑删除。
         */
        LambdaUpdateWrapper<AddressBook> markUpdateWrapper = new LambdaUpdateWrapper<>();
        markUpdateWrapper.eq(AddressBook::getId, addressId);
        markUpdateWrapper.eq(AddressBook::getUserId, currentUser.getId());
        markUpdateWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        markUpdateWrapper.set(AddressBook::getUpdateUser, currentUser.getId());
        markUpdateWrapper.set(AddressBook::getUpdateTime, LocalDateTime.now());
        addressBookMapper.update(null, markUpdateWrapper);

        int rows = addressBookMapper.deleteById(addressId);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "删除地址失败");
        }

        /*
         * 如果删除的是默认地址，剩余地址中自动选择最新一条作为默认。
         */
        if (DEFAULT_FLAG_YES.equals(existing.getDefaultFlag())) {
            ensureOneDefaultAddress(currentUser.getId(), currentUser.getId());
        }

        return true;
    }

    /**
     * 设置默认地址。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean setDefaultAddress(Long addressId) {
        validateAddressId(addressId);

        SysUser currentUser = getCurrentEnabledAppUser();

        AddressBook existing = getMyEnabledAddress(addressId, currentUser.getId());

        if (DEFAULT_FLAG_YES.equals(existing.getDefaultFlag())) {
            return true;
        }

        clearOtherDefaultAddresses(currentUser.getId(), addressId, currentUser.getId());

        LambdaUpdateWrapper<AddressBook> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AddressBook::getId, addressId);
        updateWrapper.eq(AddressBook::getUserId, currentUser.getId());
        updateWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        updateWrapper.set(AddressBook::getDefaultFlag, DEFAULT_FLAG_YES);
        updateWrapper.set(AddressBook::getUpdateUser, currentUser.getId());
        updateWrapper.set(AddressBook::getUpdateTime, LocalDateTime.now());

        int rows = addressBookMapper.update(null, updateWrapper);

        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "设置默认地址失败");
        }

        return true;
    }

    /**
     * 获取当前已启用的小程序用户。
     */
    private SysUser getCurrentEnabledAppUser() {
        StpKit.APP.checkLogin();

        Long userId = Long.valueOf(StpKit.APP.getLoginId().toString());

        SysUser user = sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_NOT_FOUND, "小程序用户不存在");
        }

        if (!USER_STATUS_ENABLED.equals(user.getUserStatus())) {
            throw new BusinessException(ErrorCodeEnum.APP_USER_DISABLED, "用户已被禁用");
        }

        return user;
    }

    /**
     * 校验并查询校园地点。
     */
    private CampusLocationDict getValidLocation(Long locationId, SysUser currentUser) {
        if (locationId == null || locationId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "校园地点ID不合法");
        }

        CampusLocationDict location = campusLocationDictMapper.selectById(locationId);

        if (location == null || isDeleted(location.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "校园地点不存在");
        }

        if (!LOCATION_STATUS_ENABLED.equals(location.getLocationStatus())) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "校园地点已禁用");
        }

        if (!currentUser.getSchoolId().equals(location.getSchoolId())
                || !currentUser.getCampusId().equals(location.getCampusId())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "无权限使用该校园地点");
        }

        return location;
    }

    /**
     * 查询当前用户自己的启用地址。
     */
    private AddressBook getMyEnabledAddress(Long addressId, Long userId) {
        LambdaQueryWrapper<AddressBook> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AddressBook::getId, addressId);
        queryWrapper.eq(AddressBook::getUserId, userId);
        queryWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        queryWrapper.last("LIMIT 1");

        AddressBook address = addressBookMapper.selectOne(queryWrapper);

        if (address == null) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "地址不存在");
        }

        return address;
    }

    /**
     * 检查用户地址数量限制。
     */
    private void checkAddressCountLimit(Long userId) {
        LambdaQueryWrapper<AddressBook> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AddressBook::getUserId, userId);
        queryWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);

        Long count = addressBookMapper.selectCount(queryWrapper);

        if (count != null && count >= MAX_ADDRESS_COUNT) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "最多只能保存20个地址");
        }
    }

    /**
     * 判断用户是否已有启用地址。
     */
    private boolean hasEnabledAddress(Long userId) {
        LambdaQueryWrapper<AddressBook> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AddressBook::getUserId, userId);
        queryWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        queryWrapper.last("LIMIT 1");

        return addressBookMapper.selectOne(queryWrapper) != null;
    }

    /**
     * 清除当前用户其他默认地址。
     *
     * @param userId 当前用户 ID
     * @param excludeAddressId 排除的地址 ID，可为空
     * @param operatorId 操作人 ID
     */
    private void clearOtherDefaultAddresses(Long userId, Long excludeAddressId, Long operatorId) {
        LambdaUpdateWrapper<AddressBook> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AddressBook::getUserId, userId);
        updateWrapper.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        updateWrapper.eq(AddressBook::getDefaultFlag, DEFAULT_FLAG_YES);

        if (excludeAddressId != null) {
            updateWrapper.ne(AddressBook::getId, excludeAddressId);
        }

        updateWrapper.set(AddressBook::getDefaultFlag, DEFAULT_FLAG_NO);
        updateWrapper.set(AddressBook::getUpdateUser, operatorId);
        updateWrapper.set(AddressBook::getUpdateTime, LocalDateTime.now());

        addressBookMapper.update(null, updateWrapper);
    }

    /**
     * 确保用户至少有一个默认地址。
     *
     * 如果没有默认地址，则把最新一条启用地址设置为默认。
     */
    private void ensureOneDefaultAddress(Long userId, Long operatorId) {
        LambdaQueryWrapper<AddressBook> defaultQuery = new LambdaQueryWrapper<>();
        defaultQuery.eq(AddressBook::getUserId, userId);
        defaultQuery.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        defaultQuery.eq(AddressBook::getDefaultFlag, DEFAULT_FLAG_YES);
        defaultQuery.last("LIMIT 1");

        AddressBook defaultAddress = addressBookMapper.selectOne(defaultQuery);

        if (defaultAddress != null) {
            return;
        }

        LambdaQueryWrapper<AddressBook> latestQuery = new LambdaQueryWrapper<>();
        latestQuery.eq(AddressBook::getUserId, userId);
        latestQuery.eq(AddressBook::getAddressStatus, ADDRESS_STATUS_ENABLED);
        latestQuery.orderByDesc(AddressBook::getUpdateTime);
        latestQuery.orderByDesc(AddressBook::getId);
        latestQuery.last("LIMIT 1");

        AddressBook latestAddress = addressBookMapper.selectOne(latestQuery);

        if (latestAddress == null) {
            return;
        }

        LambdaUpdateWrapper<AddressBook> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.eq(AddressBook::getId, latestAddress.getId());
        updateWrapper.eq(AddressBook::getUserId, userId);
        updateWrapper.set(AddressBook::getDefaultFlag, DEFAULT_FLAG_YES);
        updateWrapper.set(AddressBook::getUpdateUser, operatorId);
        updateWrapper.set(AddressBook::getUpdateTime, LocalDateTime.now());

        addressBookMapper.update(null, updateWrapper);
    }

    /**
     * 修改请求不能为空。
     */
    private void checkUpdateRequestNotEmpty(AddressUpdateRequest request) {
        if (request.getContactName() == null
                && request.getContactPhone() == null
                && request.getLocationId() == null
                && request.getAddressDetail() == null
                && request.getDefaultFlag() == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "至少传入一个需要修改的字段");
        }
    }

    /**
     * 校验地址 ID。
     */
    private void validateAddressId(Long addressId) {
        if (addressId == null || addressId <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "地址ID不合法");
        }
    }

    /**
     * 标准化默认地址标识。
     */
    private Integer normalizeDefaultFlag(Integer defaultFlag) {
        if (defaultFlag == null) {
            return DEFAULT_FLAG_NO;
        }

        if (!DEFAULT_FLAG_NO.equals(defaultFlag) && !DEFAULT_FLAG_YES.equals(defaultFlag)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "默认地址标识只能是0或1");
        }

        return defaultFlag;
    }

    /**
     * 必填字符串去空格。
     */
    private String trimRequired(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }

        return value.trim();
    }

    /**
     * 判断逻辑删除字段。
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }

    /**
     * 转 VO。
     */
    private AddressVO toAddressVO(AddressBook address) {
        AddressVO vo = new AddressVO();
        vo.setAddressId(address.getId());
        vo.setSchoolId(address.getSchoolId());
        vo.setCampusId(address.getCampusId());
        vo.setUserId(address.getUserId());
        vo.setContactName(address.getContactName());
        vo.setContactPhone(address.getContactPhone());
        vo.setLocationId(address.getLocationId());
        vo.setLocationName(address.getLocationName());
        vo.setAddressDetail(address.getAddressDetail());
        vo.setDefaultFlag(address.getDefaultFlag());
        vo.setAddressStatus(address.getAddressStatus());
        vo.setCreateTime(address.getCreateTime());
        vo.setUpdateTime(address.getUpdateTime());
        return vo;
    }
}