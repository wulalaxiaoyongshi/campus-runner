package com.campus.runner.modules.systemconfig.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.systemconfig.dto.SystemConfigQueryDTO;
import com.campus.runner.modules.systemconfig.dto.SystemConfigUpdateRequest;
import com.campus.runner.modules.systemconfig.entity.SystemConfig;
import com.campus.runner.modules.systemconfig.entity.SystemConfigHistory;
import com.campus.runner.modules.systemconfig.enums.EditableFlagEnum;
import com.campus.runner.modules.systemconfig.enums.SystemConfigStatusEnum;
import com.campus.runner.modules.systemconfig.enums.SystemConfigTypeEnum;
import com.campus.runner.modules.systemconfig.mapper.SystemConfigHistoryMapper;
import com.campus.runner.modules.systemconfig.mapper.SystemConfigMapper;
import com.campus.runner.modules.systemconfig.service.SystemConfigService;
import com.campus.runner.modules.systemconfig.vo.SystemConfigDetailVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigHistoryVO;
import com.campus.runner.modules.systemconfig.vo.SystemConfigVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统配置业务实现。
 *
 * 技术点：
 * 1. Sa-Token：获取当前后台管理员。
 * 2. MyBatis-Plus：LambdaQueryWrapper 查询。
 * 3. Spring Transaction：修改配置和写历史放在同一个事务。
 * 4. Jackson ObjectMapper：校验 JSON 类型配置值。
 * 5. BigDecimal：校验数字类型配置值。
 * 6. 数据权限：普通管理员只能操作自己 schoolId/campusId 的配置。
 */
@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl implements SystemConfigService {

    private static final Integer SUPER_ADMIN_FLAG = 1;
    private static final Integer ADMIN_STATUS_ENABLED = 1;
    private static final Long NOT_DELETED = 0L;

    private final SystemConfigMapper systemConfigMapper;
    private final SystemConfigHistoryMapper systemConfigHistoryMapper;
    private final AdminUserMapper adminUserMapper;
    private final ObjectMapper objectMapper;

    /**
     * 查询系统配置列表。
     */
    @Override
    public List<SystemConfigVO> listSystemConfigs(SystemConfigQueryDTO queryDTO) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            queryDTO = new SystemConfigQueryDTO();
        }

        LambdaQueryWrapper<SystemConfig> queryWrapper = new LambdaQueryWrapper<>();

        applyDataScopeForList(queryWrapper, currentAdmin, queryDTO.getSchoolId(), queryDTO.getCampusId());

        if (StringUtils.hasText(queryDTO.getConfigKey())) {
            queryWrapper.like(SystemConfig::getConfigKey, queryDTO.getConfigKey().trim());
        }

        if (StringUtils.hasText(queryDTO.getConfigGroup())) {
            queryWrapper.eq(SystemConfig::getConfigGroup, queryDTO.getConfigGroup().trim());
        }

        if (queryDTO.getConfigStatus() != null) {
            validateConfigStatus(queryDTO.getConfigStatus());
            queryWrapper.eq(SystemConfig::getConfigStatus, queryDTO.getConfigStatus());
        }

        if (queryDTO.getEditableFlag() != null) {
            validateEditableFlag(queryDTO.getEditableFlag());
            queryWrapper.eq(SystemConfig::getEditableFlag, queryDTO.getEditableFlag());
        }

        queryWrapper.orderByAsc(SystemConfig::getSchoolId);
        queryWrapper.orderByAsc(SystemConfig::getCampusId);
        queryWrapper.orderByAsc(SystemConfig::getConfigGroup);
        queryWrapper.orderByAsc(SystemConfig::getId);

        return systemConfigMapper.selectList(queryWrapper)
                .stream()
                .map(this::toSystemConfigVO)
                .toList();
    }

    /**
     * 查询系统配置详情。
     */
    @Override
    public SystemConfigDetailVO getSystemConfigDetail(String configKey, Long schoolId, Long campusId) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        SystemConfig config = getConfigByKeyAndScope(configKey, currentAdmin, schoolId, campusId);

        return toSystemConfigDetailVO(config);
    }

    /**
     * 修改系统配置。
     *
     * 企业级规则：
     * 1. 配置不存在，不允许修改。
     * 2. editable_flag = 0，不允许修改。
     * 3. config_status = 0，不允许修改。
     * 4. 新值必须符合 config_type。
     * 5. 修改 system_config 后，必须写 system_config_history。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateSystemConfig(String configKey,
                                      Long schoolId,
                                      Long campusId,
                                      SystemConfigUpdateRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "请求体不能为空");
        }

        AdminUser currentAdmin = getCurrentEnabledAdmin();

        SystemConfig config = getConfigByKeyAndScope(configKey, currentAdmin, schoolId, campusId);

        if (!EditableFlagEnum.EDITABLE.getCode().equals(config.getEditableFlag())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "该配置不允许后台修改");
        }

        if (!SystemConfigStatusEnum.ENABLED.getCode().equals(config.getConfigStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "配置已禁用，不允许修改");
        }

        String newValue = trimRequiredText(request.getConfigValue(), "配置值不能为空");

        validateConfigValue(config.getConfigType(), newValue);

        String oldValue = config.getConfigValue();

        LocalDateTime now = LocalDateTime.now();

        SystemConfig updateEntity = new SystemConfig();
        updateEntity.setId(config.getId());
        updateEntity.setConfigValue(newValue);
        updateEntity.setUpdateUser(currentAdmin.getId());
        updateEntity.setUpdateTime(now);

        int updateRows = systemConfigMapper.updateById(updateEntity);

        if (updateRows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改系统配置失败");
        }

        SystemConfigHistory history = new SystemConfigHistory();
        history.setSchoolId(config.getSchoolId());
        history.setCampusId(config.getCampusId());
        history.setConfigId(config.getId());
        history.setConfigKey(config.getConfigKey());
        history.setOldValue(oldValue);
        history.setNewValue(newValue);
        history.setChangeReason(trimNullableText(request.getChangeReason()));
        history.setOperatorId(currentAdmin.getId());
        history.setOperatorName(currentAdmin.getRealName() != null ? currentAdmin.getRealName() : currentAdmin.getUsername());
        history.setCreateTime(now);
        history.setUpdateTime(now);
        history.setCreateUser(currentAdmin.getId());
        history.setUpdateUser(currentAdmin.getId());
        history.setDeleted(NOT_DELETED);

        int insertRows = systemConfigHistoryMapper.insert(history);

        if (insertRows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "写入系统配置历史失败");
        }

        return true;
    }

    /**
     * 查询系统配置历史。
     */
    @Override
    public List<SystemConfigHistoryVO> listSystemConfigHistories(String configKey, Long schoolId, Long campusId) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        SystemConfig config = getConfigByKeyAndScope(configKey, currentAdmin, schoolId, campusId);

        LambdaQueryWrapper<SystemConfigHistory> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SystemConfigHistory::getSchoolId, config.getSchoolId());
        queryWrapper.eq(SystemConfigHistory::getCampusId, config.getCampusId());
        queryWrapper.eq(SystemConfigHistory::getConfigId, config.getId());
        queryWrapper.eq(SystemConfigHistory::getConfigKey, config.getConfigKey());
        queryWrapper.orderByDesc(SystemConfigHistory::getCreateTime);
        queryWrapper.orderByDesc(SystemConfigHistory::getId);

        return systemConfigHistoryMapper.selectList(queryWrapper)
                .stream()
                .map(this::toSystemConfigHistoryVO)
                .toList();
    }

    private SystemConfig getConfigByKeyAndScope(String configKey,
                                                AdminUser currentAdmin,
                                                Long requestSchoolId,
                                                Long requestCampusId) {
        String safeConfigKey = trimRequiredText(configKey, "配置键不能为空");

        LambdaQueryWrapper<SystemConfig> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SystemConfig::getConfigKey, safeConfigKey);

        if (isSuperAdmin(currentAdmin)) {
            Long scopedSchoolId = requestSchoolId != null ? requestSchoolId : currentAdmin.getSchoolId();
            Long scopedCampusId = requestCampusId != null ? requestCampusId : currentAdmin.getCampusId();

            if (scopedSchoolId != null && scopedSchoolId > 0) {
                queryWrapper.eq(SystemConfig::getSchoolId, scopedSchoolId);
            }

            if (scopedCampusId != null && scopedCampusId > 0) {
                queryWrapper.eq(SystemConfig::getCampusId, scopedCampusId);
            }
        } else {
            checkAdminSchoolCampusBound(currentAdmin);
            queryWrapper.eq(SystemConfig::getSchoolId, currentAdmin.getSchoolId());
            queryWrapper.eq(SystemConfig::getCampusId, currentAdmin.getCampusId());
        }

        queryWrapper.last("LIMIT 1");

        SystemConfig config = systemConfigMapper.selectOne(queryWrapper);

        if (config == null) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "系统配置不存在");
        }

        return config;
    }

    private void applyDataScopeForList(LambdaQueryWrapper<SystemConfig> queryWrapper,
                                       AdminUser currentAdmin,
                                       Long requestSchoolId,
                                       Long requestCampusId) {
        if (isSuperAdmin(currentAdmin)) {
            if (requestSchoolId != null) {
                queryWrapper.eq(SystemConfig::getSchoolId, requestSchoolId);
            }

            if (requestCampusId != null) {
                queryWrapper.eq(SystemConfig::getCampusId, requestCampusId);
            }

            return;
        }

        checkAdminSchoolCampusBound(currentAdmin);

        queryWrapper.eq(SystemConfig::getSchoolId, currentAdmin.getSchoolId());
        queryWrapper.eq(SystemConfig::getCampusId, currentAdmin.getCampusId());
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

    private void validateConfigStatus(Integer configStatus) {
        if (!SystemConfigStatusEnum.isValid(configStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "配置状态只能是0或1");
        }
    }

    private void validateEditableFlag(Integer editableFlag) {
        if (!EditableFlagEnum.isValid(editableFlag)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "是否允许编辑只能是0或1");
        }
    }

    private void validateConfigValue(Integer configType, String configValue) {
        if (!SystemConfigTypeEnum.isValid(configType)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "配置类型不合法");
        }

        if (SystemConfigTypeEnum.STRING.getCode().equals(configType)) {
            return;
        }

        if (SystemConfigTypeEnum.NUMBER.getCode().equals(configType)) {
            try {
                new BigDecimal(configValue);
                return;
            } catch (Exception ex) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "配置值必须是数字");
            }
        }

        if (SystemConfigTypeEnum.BOOLEAN.getCode().equals(configType)) {
            if ("true".equalsIgnoreCase(configValue)
                    || "false".equalsIgnoreCase(configValue)
                    || "1".equals(configValue)
                    || "0".equals(configValue)) {
                return;
            }

            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "配置值必须是布尔值 true/false 或 1/0");
        }

        if (SystemConfigTypeEnum.JSON.getCode().equals(configType)) {
            try {
                objectMapper.readTree(configValue);
                return;
            } catch (Exception ex) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "配置值必须是合法 JSON");
            }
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

    private SystemConfigVO toSystemConfigVO(SystemConfig config) {
        SystemConfigVO vo = new SystemConfigVO();
        vo.setConfigId(config.getId());
        vo.setSchoolId(config.getSchoolId());
        vo.setCampusId(config.getCampusId());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigValue(config.getConfigValue());
        vo.setConfigType(config.getConfigType());
        vo.setConfigGroup(config.getConfigGroup());
        vo.setConfigName(config.getConfigName());
        vo.setDescription(config.getDescription());
        vo.setConfigStatus(config.getConfigStatus());
        vo.setEditableFlag(config.getEditableFlag());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }

    private SystemConfigDetailVO toSystemConfigDetailVO(SystemConfig config) {
        SystemConfigDetailVO vo = new SystemConfigDetailVO();
        vo.setConfigId(config.getId());
        vo.setSchoolId(config.getSchoolId());
        vo.setCampusId(config.getCampusId());
        vo.setConfigKey(config.getConfigKey());
        vo.setConfigValue(config.getConfigValue());
        vo.setConfigType(config.getConfigType());
        vo.setConfigGroup(config.getConfigGroup());
        vo.setConfigName(config.getConfigName());
        vo.setDescription(config.getDescription());
        vo.setConfigStatus(config.getConfigStatus());
        vo.setEditableFlag(config.getEditableFlag());
        vo.setCreateTime(config.getCreateTime());
        vo.setUpdateTime(config.getUpdateTime());
        return vo;
    }

    private SystemConfigHistoryVO toSystemConfigHistoryVO(SystemConfigHistory history) {
        SystemConfigHistoryVO vo = new SystemConfigHistoryVO();
        vo.setHistoryId(history.getId());
        vo.setSchoolId(history.getSchoolId());
        vo.setCampusId(history.getCampusId());
        vo.setConfigId(history.getConfigId());
        vo.setConfigKey(history.getConfigKey());
        vo.setOldValue(history.getOldValue());
        vo.setNewValue(history.getNewValue());
        vo.setChangeReason(history.getChangeReason());
        vo.setOperatorId(history.getOperatorId());
        vo.setOperatorName(history.getOperatorName());
        vo.setCreateTime(history.getCreateTime());
        return vo;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}