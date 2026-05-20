package com.campus.runner.modules.auth.service.impl;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.RoleCodeConstant;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.auth.service.AdminPermissionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 管理端权限查询服务实现。
 *
 * 根据你的表结构：
 * 1. admin_user.super_admin_flag = 1 时，直接返回 SUPER_ADMIN 和 *。
 * 2. 普通管理员通过 admin_user_role.admin_user_id 关联角色。
 * 3. 角色通过 admin_role_permission 关联 admin_permission。
 * 4. 只查询 role_status = 1、permission_status = 1、deleted = 0 的数据。
 *
 * 企业级设计：
 * 1. 角色和权限结果使用 Redis 缓存，减少频繁查库。
 * 2. 管理员角色或权限变更后，必须清理对应缓存。
 * 3. 超级管理员不依赖 RBAC 关系表，避免误删关系导致超级管理员失权。
 */
@Service
@RequiredArgsConstructor
public class AdminPermissionQueryServiceImpl implements AdminPermissionQueryService {

    /**
     * 管理员角色缓存 key 前缀。
     */
    private static final String ADMIN_ROLE_CACHE_KEY_PREFIX = "admin:auth:roles:";

    /**
     * 管理员权限缓存 key 前缀。
     */
    private static final String ADMIN_PERMISSION_CACHE_KEY_PREFIX = "admin:auth:permissions:";

    /**
     * 权限缓存时间。
     *
     * 说明：
     * 1. 不能太长，否则权限变更不及时。
     * 2. 不能太短，否则缓存意义不大。
     * 3. 第一版设置 10 分钟比较合适。
     */
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final AdminUserMapper adminUserMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 查询管理员角色编码列表。
     *
     * @param adminUserId 管理员用户 ID
     * @return 角色编码列表
     */
    @Override
    public List<String> getRoleCodes(Long adminUserId) {
        AdminUser adminUser = getEnabledAdminUser(adminUserId);

        /*
         * 超级管理员直接返回 SUPER_ADMIN。
         * 不依赖 admin_user_role，避免关系表数据异常导致超级管理员失权。
         */
        if (isSuperAdmin(adminUser)) {
            return List.of(RoleCodeConstant.SUPER_ADMIN);
        }

        String cacheKey = roleCacheKey(adminUserId);

        /*
         * 先查 Redis 缓存。
         * 注意：
         * cachedRoles != null 表示命中缓存。
         * 空集合也可以是有效缓存，表示该管理员没有角色。
         */
        List<String> cachedRoles = readStringList(cacheKey);
        if (cachedRoles != null) {
            return cachedRoles;
        }

        /*
         * 缓存未命中时查数据库。
         */
        List<String> roleCodes = adminUserMapper.selectRoleCodesByAdminId(adminUserId);
        if (CollectionUtils.isEmpty(roleCodes)) {
            roleCodes = Collections.emptyList();
        }

        redisTemplate.opsForValue().set(cacheKey, roleCodes, CACHE_TTL);
        return roleCodes;
    }

    /**
     * 查询管理员权限编码列表。
     *
     * @param adminUserId 管理员用户 ID
     * @return 权限编码列表
     */
    @Override
    public List<String> getPermissionCodes(Long adminUserId) {
        AdminUser adminUser = getEnabledAdminUser(adminUserId);

        /*
         * 超级管理员拥有全部权限。
         */
        if (isSuperAdmin(adminUser)) {
            return List.of(PermissionCodeConstant.ALL);
        }

        String cacheKey = permissionCacheKey(adminUserId);

        /*
         * 先查 Redis 缓存。
         */
        List<String> cachedPermissions = readStringList(cacheKey);
        if (cachedPermissions != null) {
            return cachedPermissions;
        }

        /*
         * 缓存未命中时查数据库。
         */
        List<String> permissionCodes = adminUserMapper.selectPermissionCodesByAdminId(adminUserId);
        if (CollectionUtils.isEmpty(permissionCodes)) {
            permissionCodes = Collections.emptyList();
        }

        redisTemplate.opsForValue().set(cacheKey, permissionCodes, CACHE_TTL);
        return permissionCodes;
    }

    /**
     * 清理管理员权限缓存。
     *
     * @param adminUserId 管理员用户 ID
     */
    @Override
    public void clearPermissionCache(Long adminUserId) {
        if (adminUserId == null) {
            return;
        }

        redisTemplate.delete(roleCacheKey(adminUserId));
        redisTemplate.delete(permissionCacheKey(adminUserId));
    }

    /**
     * 查询并校验管理员状态。
     *
     * 业务含义：
     * 1. 管理员不存在，不能查询权限。
     * 2. 管理员被禁用，不能查询权限。
     *
     * @param adminUserId 管理员用户 ID
     * @return 管理员用户
     */
    private AdminUser getEnabledAdminUser(Long adminUserId) {
        if (adminUserId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED);
        }

        AdminUser adminUser = adminUserMapper.selectById(adminUserId);

        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员不存在");
        }

        if (!Integer.valueOf(1).equals(adminUser.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "管理员账号已禁用");
        }

        return adminUser;
    }

    /**
     * 判断是否超级管理员。
     *
     * @param adminUser 管理员用户
     * @return true 表示超级管理员
     */
    private boolean isSuperAdmin(AdminUser adminUser) {
        return Integer.valueOf(1).equals(adminUser.getSuperAdminFlag());
    }

    /**
     * 判断逻辑删除字段是否表示已删除。
     *
     * 你的 deleted 字段设计：
     * 0 表示未删除；
     * 删除后写入主键 ID 或时间戳。
     *
     * @param deleted 逻辑删除字段值
     * @return true 表示已删除
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }

    /**
     * 管理员角色缓存 key。
     *
     * @param adminUserId 管理员用户 ID
     * @return Redis key
     */
    private String roleCacheKey(Long adminUserId) {
        return ADMIN_ROLE_CACHE_KEY_PREFIX + adminUserId;
    }

    /**
     * 管理员权限缓存 key。
     *
     * @param adminUserId 管理员用户 ID
     * @return Redis key
     */
    private String permissionCacheKey(Long adminUserId) {
        return ADMIN_PERMISSION_CACHE_KEY_PREFIX + adminUserId;
    }

    /**
     * 从 Redis 读取字符串列表。
     *
     * 返回值说明：
     * 1. 返回 null：表示缓存不存在。
     * 2. 返回空集合：表示缓存存在，但没有角色或权限。
     * 3. 返回非空集合：表示缓存命中。
     *
     * @param cacheKey 缓存 key
     * @return 字符串列表或 null
     */
    private List<String> readStringList(String cacheKey) {
        Object value = redisTemplate.opsForValue().get(cacheKey);

        if (value == null) {
            return null;
        }

        if (!(value instanceof List<?> rawList)) {
            return null;
        }

        List<String> result = new ArrayList<>();
        for (Object item : rawList) {
            if (item != null) {
                result.add(String.valueOf(item));
            }
        }

        return result;
    }
}