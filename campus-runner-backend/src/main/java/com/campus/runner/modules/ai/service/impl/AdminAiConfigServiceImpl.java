package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.ai.cache.AiCacheService;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.AiModelConfigUpdateDTO;
import com.campus.runner.modules.ai.dto.AiToolCallLogPageQueryDTO;
import com.campus.runner.modules.ai.dto.AiToolUpdateDTO;
import com.campus.runner.modules.ai.entity.AiModelConfig;
import com.campus.runner.modules.ai.entity.AiToolCallLog;
import com.campus.runner.modules.ai.entity.AiToolDefinition;
import com.campus.runner.modules.ai.enums.AiEnabledStatusEnum;
import com.campus.runner.modules.ai.enums.AiPromptSceneEnum;
import com.campus.runner.modules.ai.enums.AiProviderEnum;
import com.campus.runner.modules.ai.enums.AiToolCallStatusEnum;
import com.campus.runner.modules.ai.enums.AiToolRiskLevelEnum;
import com.campus.runner.modules.ai.mapper.AiModelConfigMapper;
import com.campus.runner.modules.ai.mapper.AiToolCallLogMapper;
import com.campus.runner.modules.ai.mapper.AiToolDefinitionMapper;
import com.campus.runner.modules.ai.service.AdminAiConfigService;
import com.campus.runner.modules.ai.vo.AiModelConfigVO;
import com.campus.runner.modules.ai.vo.AiToolCallLogVO;
import com.campus.runner.modules.ai.vo.AiToolDefinitionVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * P11 后台 AI 配置 Service 实现。
 *
 * 本类实现 AdminAiConfig 的 5 个接口：
 * 1. 查询 AI 模型配置；
 * 2. 修改 AI 模型配置；
 * 3. 分页查询 AI 工具调用日志；
 * 4. 查询 AI 工具白名单；
 * 5. 修改 AI 工具启用配置。
 *
 * 企业级点：
 * 1. 查询配置优先走 Redis，未命中再查 MySQL。
 * 2. 修改配置使用幂等 requestId。
 * 3. 修改配置使用 version 乐观锁。
 * 4. 修改后清理 Redis 缓存。
 * 5. AI 密钥只返回 secretRef，不返回真实 API Key。
 * 6. 工具调用日志只展示数据库中已经脱敏的 input/result。
 */
@Service
@RequiredArgsConstructor
public class AdminAiConfigServiceImpl implements AdminAiConfigService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final String MODEL_CONFIG_UPDATE_KEY_PREFIX =
            "AI:MODEL_CONFIG:UPDATE:";

    private static final String TOOL_CONFIG_UPDATE_KEY_PREFIX =
            "AI:TOOL_CONFIG:UPDATE:";

    private final AiModelConfigMapper aiModelConfigMapper;

    private final AiToolDefinitionMapper aiToolDefinitionMapper;

    private final AiToolCallLogMapper aiToolCallLogMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final AiCacheService aiCacheService;

    private final AiProperties aiProperties;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 查询 AI 模型配置
    // =========================================================

    @Override
    public AiModelConfigVO getModelConfig(
            String profileCode) {

        String normalizedProfileCode =
                normalizeCode(profileCode);

        if (!StringUtils.hasText(normalizedProfileCode)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "AI模型配置编码不能为空"
            );
        }

        AiModelConfig cached =
                aiCacheService.getModelConfig(
                        normalizedProfileCode
                );

        if (cached != null
                && !isDeleted(cached.getDeleted())) {
            return toModelConfigVO(cached);
        }

        AiModelConfig config =
                aiModelConfigMapper.selectByProfileCode(
                        normalizedProfileCode
                );

        if (config == null
                || isDeleted(config.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_NOT_FOUND
            );
        }

        aiCacheService.putModelConfig(
                normalizedProfileCode,
                config
        );

        return toModelConfigVO(config);
    }

    // =========================================================
    // 2. 修改 AI 模型配置
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiModelConfigVO updateModelConfig(
            String profileCode,
            AiModelConfigUpdateDTO updateDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        String normalizedProfileCode =
                normalizeCode(profileCode);

        normalizeModelConfigUpdateDTO(updateDTO);
        validateModelConfigUpdateDTO(
                normalizedProfileCode,
                updateDTO
        );

        AiModelConfig existing =
                aiModelConfigMapper.selectByProfileCode(
                        normalizedProfileCode
                );

        if (existing == null
                || isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_NOT_FOUND
            );
        }

        String idempotentKey =
                MODEL_CONFIG_UPDATE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + normalizedProfileCode
                        + ":"
                        + updateDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_MODEL_CONFIG_UPDATE",
                                "profileCode",
                                normalizedProfileCode,
                                "profileName",
                                updateDTO.getProfileName(),
                                "provider",
                                updateDTO.getProvider(),
                                "chatModel",
                                updateDTO.getChatModel(),
                                "embeddingModel",
                                defaultString(updateDTO.getEmbeddingModel()),
                                "temperature",
                                updateDTO.getTemperature(),
                                "maxTokens",
                                updateDTO.getMaxTokens(),
                                "timeoutSeconds",
                                updateDTO.getTimeoutSeconds(),
                                "dailyQuota",
                                updateDTO.getDailyQuota(),
                                "monthlyQuota",
                                updateDTO.getMonthlyQuota(),
                                "enabled",
                                updateDTO.getEnabled(),
                                "secretRef",
                                updateDTO.getSecretRef(),
                                "remark",
                                defaultString(updateDTO.getRemark()),
                                "version",
                                updateDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_MODEL_CONFIG_UPDATE
                        .getCode(),
                existing.getId(),
                normalizedProfileCode,
                requestHash,
                null,
                currentAdmin.getId(),
                AiModelConfigVO.class,
                () -> doUpdateModelConfig(
                        normalizedProfileCode,
                        updateDTO,
                        currentAdmin
                )
        );
    }

    private AiModelConfigVO doUpdateModelConfig(
            String profileCode,
            AiModelConfigUpdateDTO updateDTO,
            AdminUser currentAdmin) {

        AiModelConfig locked =
                aiModelConfigMapper.selectByProfileCodeForUpdate(
                        profileCode
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_NOT_FOUND
            );
        }

        if (!updateDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_CONCURRENT_CHANGED
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiModelConfig> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiModelConfig::getId,
                locked.getId()
        );
        wrapper.eq(
                AiModelConfig::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiModelConfig::getVersion,
                updateDTO.getVersion()
        );

        wrapper.set(
                AiModelConfig::getProfileName,
                updateDTO.getProfileName()
        );
        wrapper.set(
                AiModelConfig::getProvider,
                updateDTO.getProvider()
        );
        wrapper.set(
                AiModelConfig::getChatModel,
                updateDTO.getChatModel()
        );
        wrapper.set(
                AiModelConfig::getEmbeddingModel,
                updateDTO.getEmbeddingModel()
        );
        wrapper.set(
                AiModelConfig::getTemperature,
                updateDTO.getTemperature()
        );
        wrapper.set(
                AiModelConfig::getMaxTokens,
                updateDTO.getMaxTokens()
        );
        wrapper.set(
                AiModelConfig::getTimeoutSeconds,
                updateDTO.getTimeoutSeconds()
        );
        wrapper.set(
                AiModelConfig::getDailyQuota,
                updateDTO.getDailyQuota()
        );
        wrapper.set(
                AiModelConfig::getMonthlyQuota,
                updateDTO.getMonthlyQuota()
        );
        wrapper.set(
                AiModelConfig::getEnabled,
                updateDTO.getEnabled()
        );
        wrapper.set(
                AiModelConfig::getSecretRef,
                updateDTO.getSecretRef()
        );
        wrapper.set(
                AiModelConfig::getRemark,
                updateDTO.getRemark()
        );
        wrapper.set(
                AiModelConfig::getUpdateUser,
                currentAdmin.getId()
        );
        wrapper.set(
                AiModelConfig::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                aiModelConfigMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_CONCURRENT_CHANGED
            );
        }

        aiCacheService.evictModelConfig(
                profileCode
        );

        AiModelConfig updated =
                aiModelConfigMapper.selectByProfileCode(
                        profileCode
                );

        aiCacheService.putModelConfig(
                profileCode,
                updated
        );

        return toModelConfigVO(updated);
    }

    // =========================================================
    // 3. 分页查询 AI 工具调用日志
    // =========================================================

    @Override
    public PageResult<AiToolCallLogVO> pageToolCallLogs(
            AiToolCallLogPageQueryDTO queryDTO) {

        getCurrentEnabledAdmin();

        normalizeToolCallLogQuery(
                queryDTO
        );
        validateToolCallLogQuery(
                queryDTO
        );

        LambdaQueryWrapper<AiToolCallLog> wrapper =
                new LambdaQueryWrapper<>();

        if (StringUtils.hasText(queryDTO.getToolCallId())) {
            wrapper.eq(
                    AiToolCallLog::getToolCallId,
                    queryDTO.getToolCallId()
            );
        }

        if (queryDTO.getSessionId() != null) {
            wrapper.eq(
                    AiToolCallLog::getSessionId,
                    queryDTO.getSessionId()
            );
        }

        if (queryDTO.getMessageId() != null) {
            wrapper.eq(
                    AiToolCallLog::getMessageId,
                    queryDTO.getMessageId()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    AiToolCallLog::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getAdminId() != null) {
            wrapper.eq(
                    AiToolCallLog::getAdminId,
                    queryDTO.getAdminId()
            );
        }

        if (StringUtils.hasText(queryDTO.getScene())) {
            wrapper.eq(
                    AiToolCallLog::getScene,
                    queryDTO.getScene()
            );
        }

        if (StringUtils.hasText(queryDTO.getToolName())) {
            wrapper.eq(
                    AiToolCallLog::getToolName,
                    queryDTO.getToolName()
            );
        }

        if (queryDTO.getCallStatus() != null) {
            wrapper.eq(
                    AiToolCallLog::getCallStatus,
                    queryDTO.getCallStatus()
            );
        }

        if (StringUtils.hasText(queryDTO.getTraceId())) {
            wrapper.eq(
                    AiToolCallLog::getTraceId,
                    queryDTO.getTraceId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    AiToolCallLog::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    AiToolCallLog::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                AiToolCallLog::getCreateTime
        );
        wrapper.orderByDesc(
                AiToolCallLog::getId
        );

        Page<AiToolCallLog> page =
                aiToolCallLogMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AiToolCallLogVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toToolCallLogVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 4. 查询 AI 工具白名单
    // =========================================================

    @Override
    public List<AiToolDefinitionVO> listTools() {

        getCurrentEnabledAdmin();

        List<AiToolDefinition> cached =
                aiCacheService.getAllTools();

        if (cached != null) {
            return cached.stream()
                    .filter(item -> item != null
                            && !isDeleted(item.getDeleted()))
                    .map(this::toToolDefinitionVO)
                    .toList();
        }

        LambdaQueryWrapper<AiToolDefinition> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.orderByAsc(
                AiToolDefinition::getRiskLevel
        );
        wrapper.orderByAsc(
                AiToolDefinition::getToolName
        );

        List<AiToolDefinition> tools =
                aiToolDefinitionMapper.selectList(
                        wrapper
                );

        aiCacheService.putAllTools(
                tools
        );

        return tools.stream()
                .map(this::toToolDefinitionVO)
                .toList();
    }

    // =========================================================
    // 5. 修改 AI 工具启用配置
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiToolDefinitionVO updateTool(
            String toolName,
            AiToolUpdateDTO updateDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        String normalizedToolName =
                normalizeCode(toolName);

        normalizeToolUpdateDTO(updateDTO);
        validateToolUpdateDTO(
                normalizedToolName,
                updateDTO
        );

        AiToolDefinition existing =
                aiToolDefinitionMapper.selectByToolName(
                        normalizedToolName
                );

        if (existing == null
                || isDeleted(existing.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_NOT_FOUND
            );
        }

        String idempotentKey =
                TOOL_CONFIG_UPDATE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + normalizedToolName
                        + ":"
                        + updateDTO.getRequestId();

        String requestHash =
                buildRequestHash(
                        buildRequestMap(
                                "operation",
                                "AI_TOOL_CONFIG_UPDATE",
                                "toolName",
                                normalizedToolName,
                                "toolDesc",
                                updateDTO.getToolDesc(),
                                "inputSchemaJson",
                                updateDTO.getInputSchemaJson(),
                                "riskLevel",
                                updateDTO.getRiskLevel(),
                                "enabled",
                                updateDTO.getEnabled(),
                                "timeoutSeconds",
                                updateDTO.getTimeoutSeconds(),
                                "rateLimitPerMinute",
                                updateDTO.getRateLimitPerMinute(),
                                "remark",
                                defaultString(updateDTO.getRemark()),
                                "version",
                                updateDTO.getVersion()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .AI_TOOL_CONFIG_UPDATE
                        .getCode(),
                existing.getId(),
                normalizedToolName,
                requestHash,
                null,
                currentAdmin.getId(),
                AiToolDefinitionVO.class,
                () -> doUpdateTool(
                        normalizedToolName,
                        updateDTO,
                        currentAdmin
                )
        );
    }

    private AiToolDefinitionVO doUpdateTool(
            String toolName,
            AiToolUpdateDTO updateDTO,
            AdminUser currentAdmin) {

        AiToolDefinition locked =
                aiToolDefinitionMapper.selectByToolNameForUpdate(
                        toolName
                );

        if (locked == null
                || isDeleted(locked.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_NOT_FOUND
            );
        }

        if (!updateDTO.getVersion()
                .equals(locked.getVersion())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONCURRENT_CHANGED
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<AiToolDefinition> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                AiToolDefinition::getId,
                locked.getId()
        );
        wrapper.eq(
                AiToolDefinition::getDeleted,
                NOT_DELETED
        );
        wrapper.eq(
                AiToolDefinition::getVersion,
                updateDTO.getVersion()
        );

        wrapper.set(
                AiToolDefinition::getToolDesc,
                updateDTO.getToolDesc()
        );
        wrapper.set(
                AiToolDefinition::getInputSchemaJson,
                updateDTO.getInputSchemaJson()
        );
        wrapper.set(
                AiToolDefinition::getRiskLevel,
                updateDTO.getRiskLevel()
        );
        wrapper.set(
                AiToolDefinition::getEnabled,
                updateDTO.getEnabled()
        );
        wrapper.set(
                AiToolDefinition::getTimeoutSeconds,
                updateDTO.getTimeoutSeconds()
        );
        wrapper.set(
                AiToolDefinition::getRateLimitPerMinute,
                updateDTO.getRateLimitPerMinute()
        );
        wrapper.set(
                AiToolDefinition::getRemark,
                updateDTO.getRemark()
        );
        wrapper.set(
                AiToolDefinition::getUpdateUser,
                currentAdmin.getId()
        );
        wrapper.set(
                AiToolDefinition::getUpdateTime,
                now
        );
        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                aiToolDefinitionMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONCURRENT_CHANGED
            );
        }

        aiCacheService.evictToolCaches(
                toolName
        );

        AiToolDefinition updated =
                aiToolDefinitionMapper.selectByToolName(
                        toolName
                );

        aiCacheService.putTool(
                toolName,
                updated
        );

        return toToolDefinitionVO(updated);
    }

    // =========================================================
    // 当前管理员
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "后台管理员未登录"
            );
        }

        Long adminId =
                Long.valueOf(
                        loginId.toString()
                );

        AdminUser adminUser =
                adminUserMapper.selectById(
                        adminId
                );

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "后台管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "后台管理员已禁用"
            );
        }

        return adminUser;
    }

    // =========================================================
    // DTO 标准化与校验
    // =========================================================

    private void normalizeModelConfigUpdateDTO(
            AiModelConfigUpdateDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setProfileName(
                trimToNull(dto.getProfileName())
        );
        dto.setProvider(
                normalizeCode(dto.getProvider())
        );
        dto.setChatModel(
                trimToNull(dto.getChatModel())
        );
        dto.setEmbeddingModel(
                trimToNull(dto.getEmbeddingModel())
        );
        dto.setSecretRef(
                normalizeCode(dto.getSecretRef())
        );
        dto.setRemark(
                trimToNull(dto.getRemark())
        );
    }

    private void validateModelConfigUpdateDTO(
            String profileCode,
            AiModelConfigUpdateDTO dto) {

        if (!StringUtils.hasText(profileCode)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "AI模型配置编码不能为空"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (!AiProviderEnum.isValid(
                dto.getProvider())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_PROVIDER_NOT_SUPPORTED
            );
        }

        if (!AiEnabledStatusEnum.isValid(
                dto.getEnabled())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "enabled只能是0或1"
            );
        }

        if (!StringUtils.hasText(
                dto.getProfileName())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "配置名称不能为空"
            );
        }

        if (!StringUtils.hasText(
                dto.getChatModel())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "聊天模型不能为空"
            );
        }

        if (!StringUtils.hasText(
                dto.getSecretRef())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_SECRET_REF_INVALID
            );
        }

        if (!dto.getSecretRef()
                .matches("^[A-Z][A-Z0-9_]{2,127}$")) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_SECRET_REF_INVALID,
                    "secretRef只能使用大写字母、数字和下划线，例如 OPENAI_API_KEY"
            );
        }

        if (dto.getTemperature() == null
                || dto.getTemperature()
                .compareTo(java.math.BigDecimal.ZERO) < 0
                || dto.getTemperature()
                .compareTo(new java.math.BigDecimal("2.00")) > 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "temperature必须在0到2之间"
            );
        }

        if (dto.getMaxTokens() == null
                || dto.getMaxTokens() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "maxTokens必须大于0"
            );
        }

        if (dto.getTimeoutSeconds() == null
                || dto.getTimeoutSeconds() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "timeoutSeconds必须大于0"
            );
        }

        if (dto.getDailyQuota() == null
                || dto.getDailyQuota() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "dailyQuota不能小于0"
            );
        }

        if (dto.getMonthlyQuota() == null
                || dto.getMonthlyQuota() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "monthlyQuota不能小于0"
            );
        }

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_MODEL_CONFIG_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeToolUpdateDTO(
            AiToolUpdateDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );
        dto.setToolDesc(
                trimToNull(dto.getToolDesc())
        );
        dto.setInputSchemaJson(
                trimToNull(dto.getInputSchemaJson())
        );
        dto.setRemark(
                trimToNull(dto.getRemark())
        );
    }

    private void validateToolUpdateDTO(
            String toolName,
            AiToolUpdateDTO dto) {

        if (!StringUtils.hasText(toolName)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "AI工具名称不能为空"
            );
        }

        validateRequestId(
                dto.getRequestId()
        );

        if (!StringUtils.hasText(
                dto.getToolDesc())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "工具描述不能为空"
            );
        }

        validateJson(
                dto.getInputSchemaJson(),
                ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                "工具入参Schema必须是合法JSON"
        );

        if (!AiToolRiskLevelEnum.isValid(
                dto.getRiskLevel())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "工具风险等级不合法"
            );
        }

        if (!AiEnabledStatusEnum.isValid(
                dto.getEnabled())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "enabled只能是0或1"
            );
        }

        if (dto.getTimeoutSeconds() == null
                || dto.getTimeoutSeconds() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "工具超时时间必须大于0"
            );
        }

        if (dto.getRateLimitPerMinute() == null
                || dto.getRateLimitPerMinute() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "工具限流次数必须大于0"
            );
        }

        if (dto.getVersion() == null
                || dto.getVersion() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CONFIG_INVALID,
                    "version不合法"
            );
        }
    }

    private void normalizeToolCallLogQuery(
            AiToolCallLogPageQueryDTO queryDTO) {

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        Integer maxPageSize =
                aiProperties.getRule()
                        .getMaxPageSize();

        if (maxPageSize == null || maxPageSize <= 0) {
            maxPageSize = 100;
        }

        if (queryDTO.getPageSize() > maxPageSize) {
            queryDTO.setPageSize(
                    Long.valueOf(maxPageSize)
            );
        }

        queryDTO.setToolCallId(
                trimToNull(queryDTO.getToolCallId())
        );
        queryDTO.setScene(
                normalizeCode(queryDTO.getScene())
        );
        queryDTO.setToolName(
                trimToNull(queryDTO.getToolName())
        );
        queryDTO.setTraceId(
                trimToNull(queryDTO.getTraceId())
        );
    }

    private void validateToolCallLogQuery(
            AiToolCallLogPageQueryDTO queryDTO) {

        if (queryDTO.getCallStatus() != null
                && !AiToolCallStatusEnum.isValid(
                queryDTO.getCallStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CALL_LOG_QUERY_INVALID,
                    "工具调用状态不合法"
            );
        }

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_TOOL_CALL_LOG_QUERY_INVALID,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private void validateRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (requestId.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度不能超过64位"
            );
        }
    }

    private void validateJson(
            String json,
            ErrorCodeEnum errorCode,
            String message) {

        if (!StringUtils.hasText(json)) {
            throw new BusinessException(
                    errorCode,
                    message
            );
        }

        try {
            objectMapper.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    errorCode,
                    message
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private AiModelConfigVO toModelConfigVO(
            AiModelConfig item) {

        if (item == null) {
            return null;
        }

        return AiModelConfigVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .profileCode(item.getProfileCode())
                .profileName(item.getProfileName())
                .provider(item.getProvider())
                .providerName(
                        AiProviderEnum.getDesc(
                                item.getProvider()
                        )
                )
                .chatModel(item.getChatModel())
                .embeddingModel(item.getEmbeddingModel())
                .temperature(item.getTemperature())
                .maxTokens(item.getMaxTokens())
                .timeoutSeconds(item.getTimeoutSeconds())
                .dailyQuota(item.getDailyQuota())
                .monthlyQuota(item.getMonthlyQuota())
                .enabled(item.getEnabled())
                .enabledName(
                        AiEnabledStatusEnum.getDesc(
                                item.getEnabled()
                        )
                )
                .secretRef(item.getSecretRef())
                .remark(item.getRemark())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private AiToolDefinitionVO toToolDefinitionVO(
            AiToolDefinition item) {

        if (item == null) {
            return null;
        }

        return AiToolDefinitionVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .toolName(item.getToolName())
                .toolDesc(item.getToolDesc())
                .inputSchemaJson(item.getInputSchemaJson())
                .riskLevel(item.getRiskLevel())
                .riskLevelName(
                        AiToolRiskLevelEnum.getDesc(
                                item.getRiskLevel()
                        )
                )
                .enabled(item.getEnabled())
                .enabledName(
                        AiEnabledStatusEnum.getDesc(
                                item.getEnabled()
                        )
                )
                .timeoutSeconds(item.getTimeoutSeconds())
                .rateLimitPerMinute(item.getRateLimitPerMinute())
                .remark(item.getRemark())
                .version(item.getVersion())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    private AiToolCallLogVO toToolCallLogVO(
            AiToolCallLog item) {

        if (item == null) {
            return null;
        }

        return AiToolCallLogVO
                .builder()
                .id(item.getId())
                .schoolId(item.getSchoolId())
                .campusId(item.getCampusId())
                .toolCallId(item.getToolCallId())
                .sessionId(item.getSessionId())
                .messageId(item.getMessageId())
                .userId(item.getUserId())
                .adminId(item.getAdminId())
                .scene(item.getScene())
                .sceneName(
                        AiPromptSceneEnum.getDesc(
                                item.getScene()
                        )
                )
                .toolName(item.getToolName())
                .inputJsonMasked(item.getInputJsonMasked())
                .resultJsonMasked(item.getResultJsonMasked())
                .callStatus(item.getCallStatus())
                .callStatusName(
                        AiToolCallStatusEnum.getDesc(
                                item.getCallStatus()
                        )
                )
                .durationMs(item.getDurationMs())
                .errorCode(item.getErrorCode())
                .errorMessage(item.getErrorMessage())
                .traceId(item.getTraceId())
                .createTime(item.getCreateTime())
                .updateTime(item.getUpdateTime())
                .build();
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private Map<String, Object> buildRequestMap(
            Object... keyValues) {

        if (keyValues == null
                || keyValues.length % 2 != 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要参数数量不合法"
            );
        }

        Map<String, Object> result =
                new TreeMap<>();

        for (int i = 0; i < keyValues.length; i += 2) {
            Object key =
                    keyValues[i];

            if (!(key instanceof String keyString)
                    || !StringUtils.hasText(keyString)) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "请求摘要参数key不合法"
                );
            }

            result.put(
                    keyString,
                    keyValues[i + 1]
            );
        }

        return result;
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(
                                    requestParams
                            )
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hashBytes =
                    digest.digest(
                            canonicalJson.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(hashBytes);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String normalizeCode(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(
            Object value) {

        return value == null
                ? ""
                : String.valueOf(value);
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}