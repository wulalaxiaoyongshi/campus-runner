package com.campus.runner.modules.admin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.IdResponse;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.dto.AdminCreateRequest;
import com.campus.runner.modules.admin.dto.AdminPageQueryDTO;
import com.campus.runner.modules.admin.dto.AdminRoleUpdateRequest;
import com.campus.runner.modules.admin.dto.AdminStatusUpdateRequest;
import com.campus.runner.modules.admin.dto.RoleCreateRequest;
import com.campus.runner.modules.admin.dto.RolePermissionUpdateRequest;
import com.campus.runner.modules.admin.entity.AdminPermission;
import com.campus.runner.modules.admin.entity.AdminRole;
import com.campus.runner.modules.admin.entity.AdminRolePermission;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.entity.AdminUserRole;
import com.campus.runner.modules.admin.mapper.AdminPermissionMapper;
import com.campus.runner.modules.admin.mapper.AdminRoleMapper;
import com.campus.runner.modules.admin.mapper.AdminRolePermissionMapper;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.admin.mapper.AdminUserRoleMapper;
import com.campus.runner.modules.admin.service.AdminRbacService;
import com.campus.runner.modules.admin.vo.AdminVO;
import com.campus.runner.modules.admin.vo.PermissionTreeVO;
import com.campus.runner.modules.admin.vo.RoleVO;
import com.campus.runner.modules.auth.service.AdminPermissionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Admin RBAC 业务实现类。
 *
 * 作用：
 * 1. 实现后台管理员、角色、权限管理业务。
 * 2. 处理参数二次校验、事务控制、缓存清理、超级管理员保护。
 * 3. Controller 不直接操作数据库。
 */
@Service
@RequiredArgsConstructor
public class AdminRbacServiceImpl implements AdminRbacService {

    private static final Integer STATUS_DISABLED = 0;
    private static final Integer STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG_NO = 0;
    private static final Integer SUPER_ADMIN_FLAG_YES = 1;

    private static final Integer DEFAULT_SORT_NO = 0;

    private static final String SUPER_ADMIN_ROLE_CODE = "SUPER_ADMIN";

    private final AdminUserMapper adminUserMapper;
    private final AdminRoleMapper adminRoleMapper;
    private final AdminUserRoleMapper adminUserRoleMapper;
    private final AdminPermissionMapper adminPermissionMapper;
    private final AdminRolePermissionMapper adminRolePermissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final AdminPermissionQueryService adminPermissionQueryService;

    /**
     * 管理员分页查询。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验分页参数和状态参数。
     * 3. 根据 username、adminStatus 动态查询。
     * 4. 非超级管理员只查询同学校、同校区管理员。
     * 5. 转换为接口文档要求的 AdminVO。
     *
     * @param queryDTO 查询条件
     * @return 管理员分页结果
     */
    @Override
    public PageResult<AdminVO> pageAdmins(AdminPageQueryDTO queryDTO) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        if (queryDTO == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "查询参数不能为空");
        }

        Long pageNo = toLongOrDefault(queryDTO.getPageNo(), 1L);
        Long pageSize = toLongOrDefault(queryDTO.getPageSize(), 10L);

        if (pageNo < 1) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "pageNo 不能小于 1");
        }

        if (pageSize < 1 || pageSize > 100) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "pageSize 必须在 1 到 100 之间");
        }

        Integer adminStatus = queryDTO.getAdminStatus();
        if (adminStatus != null && !STATUS_DISABLED.equals(adminStatus) && !STATUS_ENABLED.equals(adminStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "adminStatus 只能是 0 或 1");
        }

        LambdaQueryWrapper<AdminUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminUser::getDeleted, 0L);

        if (StringUtils.hasText(queryDTO.getUsername())) {
            queryWrapper.like(AdminUser::getUsername, queryDTO.getUsername().trim());
        }

        if (adminStatus != null) {
            queryWrapper.eq(AdminUser::getAdminStatus, adminStatus);
        }

        /*
         * 企业级多校区隔离：
         * 1. 超级管理员可以查看全部。
         * 2. 普通管理员只能查看自己学校、校区的数据。
         */
        if (!isSuperAdmin(currentAdmin)) {
            queryWrapper.eq(AdminUser::getSchoolId, currentAdmin.getSchoolId());
            queryWrapper.eq(AdminUser::getCampusId, currentAdmin.getCampusId());
        }

        queryWrapper.orderByDesc(AdminUser::getId);

        IPage<AdminUser> page = adminUserMapper.selectPage(new Page<>(pageNo, pageSize), queryWrapper);

        List<AdminVO> records = page.getRecords()
                .stream()
                .map(this::toAdminVO)
                .collect(Collectors.toList());

        return PageResult.of(records, page.getTotal(), pageNo, pageSize);
    }

    /**
     * 新增管理员。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验用户名唯一。
     * 3. 校验角色存在且启用。
     * 4. 禁止分配超级管理员角色。
     * 5. 使用 BCrypt 加密密码。
     * 6. 插入 admin_user。
     * 7. 插入 admin_user_role。
     * 8. 清理新管理员权限缓存。
     *
     * @param request 新增管理员请求
     * @return 新管理员 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IdResponse createAdmin(AdminCreateRequest request) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Long operatorId = currentAdmin.getId();

        String username = trim(request.getUsername());
        String realName = trim(request.getRealName());
        String phone = trim(request.getPhone());
        String email = trim(request.getEmail());

        checkUsernameNotExists(username);

        List<Long> roleIds = normalizeAllowEmptyIds(request.getRoleIds(), "角色ID不合法");
        List<AdminRole> roles = checkAndGetEnabledRoles(roleIds, true);

        AdminUser adminUser = new AdminUser();
        adminUser.setSchoolId(currentAdmin.getSchoolId());
        adminUser.setCampusId(currentAdmin.getCampusId());
        adminUser.setUsername(username);
        adminUser.setPassword(passwordEncoder.encode(request.getPassword()));
        adminUser.setRealName(realName);
        adminUser.setPhone(phone);
        adminUser.setEmail(email);
        adminUser.setAdminStatus(STATUS_ENABLED);
        adminUser.setSuperAdminFlag(SUPER_ADMIN_FLAG_NO);
        adminUser.setRemark(null);
        adminUser.setCreateTime(LocalDateTime.now());
        adminUser.setUpdateTime(LocalDateTime.now());
        adminUser.setCreateUser(operatorId);
        adminUser.setUpdateUser(operatorId);
        adminUser.setDeleted(0L);

        int adminRows = adminUserMapper.insert(adminUser);
        if (adminRows != 1 || adminUser.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "新增管理员失败");
        }

        insertAdminUserRoles(adminUser.getId(), roles, operatorId);

        adminPermissionQueryService.clearPermissionCache(adminUser.getId());

        return IdResponse.of(adminUser.getId());
    }

    /**
     * 修改管理员状态。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验目标管理员存在。
     * 3. 禁止修改超级管理员状态。
     * 4. 禁止禁用自己。
     * 5. 更新状态和原因。
     * 6. 禁用时立即踢下线。
     * 7. 清理目标管理员权限缓存。
     *
     * @param adminId 管理员 ID
     * @param request 状态修改请求
     * @return true 表示修改成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateAdminStatus(Long adminId, AdminStatusUpdateRequest request) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Long operatorId = currentAdmin.getId();

        checkPositiveId(adminId, "管理员ID不合法");

        AdminUser targetAdmin = getExistingAdmin(adminId);

        if (isSuperAdmin(targetAdmin)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能修改超级管理员状态");
        }

        if (operatorId.equals(adminId) && STATUS_DISABLED.equals(request.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能禁用当前登录管理员自己");
        }

        AdminUser updateEntity = new AdminUser();
        updateEntity.setId(adminId);
        updateEntity.setAdminStatus(request.getAdminStatus());
        updateEntity.setRemark("状态变更原因：" + trim(request.getReason()));
        updateEntity.setUpdateTime(LocalDateTime.now());
        updateEntity.setUpdateUser(operatorId);

        int rows = adminUserMapper.updateById(updateEntity);
        if (rows != 1) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "修改管理员状态失败");
        }

        adminPermissionQueryService.clearPermissionCache(adminId);

        if (STATUS_DISABLED.equals(request.getAdminStatus())) {
            StpKit.ADMIN.logout(adminId);
        }

        return Boolean.TRUE;
    }

    /**
     * 给管理员分配角色。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验目标管理员存在。
     * 3. 禁止修改超级管理员角色。
     * 4. 禁止修改自己的角色。
     * 5. 校验角色存在且启用。
     * 6. 逻辑删除旧角色绑定。
     * 7. 新增新角色绑定。
     * 8. 清理目标管理员权限缓存。
     *
     * @param adminId 管理员 ID
     * @param request 角色分配请求
     * @return true 表示分配成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateAdminRoles(Long adminId, AdminRoleUpdateRequest request) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Long operatorId = currentAdmin.getId();

        checkPositiveId(adminId, "管理员ID不合法");

        AdminUser targetAdmin = getExistingAdmin(adminId);

        if (isSuperAdmin(targetAdmin)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能修改超级管理员角色");
        }

        if (operatorId.equals(adminId)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能修改当前登录管理员自己的角色");
        }

        List<Long> roleIds = normalizeRequiredIds(request.getRoleIds(), "至少选择一个角色");
        List<AdminRole> roles = checkAndGetEnabledRoles(roleIds, true);

        logicalDeleteAdminRoles(adminId, operatorId);
        insertAdminUserRoles(adminId, roles, operatorId);

        adminPermissionQueryService.clearPermissionCache(adminId);

        return Boolean.TRUE;
    }

    /**
     * 查询角色列表。
     *
     * @return 角色列表
     */
    @Override
    public List<RoleVO> listRoles() {
        LambdaQueryWrapper<AdminRole> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminRole::getDeleted, 0L);
        queryWrapper.orderByAsc(AdminRole::getSortNo);
        queryWrapper.orderByAsc(AdminRole::getId);

        return adminRoleMapper.selectList(queryWrapper)
                .stream()
                .map(this::toRoleVO)
                .collect(Collectors.toList());
    }

    /**
     * 新增角色。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验角色编码唯一。
     * 3. 禁止创建 SUPER_ADMIN 角色。
     * 4. 插入 admin_role。
     * 5. 返回角色 ID。
     *
     * @param request 新增角色请求
     * @return 新角色 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public IdResponse createRole(RoleCreateRequest request) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();
        Long operatorId = currentAdmin.getId();

        String roleCode = trim(request.getRoleCode());
        String roleName = trim(request.getRoleName());
        String remark = trim(request.getRemark());

        if (SUPER_ADMIN_ROLE_CODE.equals(roleCode)) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能通过接口创建超级管理员角色");
        }

        checkRoleCodeNotExists(roleCode);

        Integer roleStatus = request.getRoleStatus() == null ? STATUS_ENABLED : request.getRoleStatus();
        if (!STATUS_DISABLED.equals(roleStatus) && !STATUS_ENABLED.equals(roleStatus)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "roleStatus 只能是 0 或 1");
        }

        AdminRole role = new AdminRole();
        role.setRoleCode(roleCode);
        role.setRoleName(roleName);
        role.setRoleStatus(roleStatus);
        role.setSortNo(request.getSortNo() == null ? DEFAULT_SORT_NO : request.getSortNo());
        role.setRemark(remark);
        role.setCreateTime(LocalDateTime.now());
        role.setUpdateTime(LocalDateTime.now());
        role.setCreateUser(operatorId);
        role.setUpdateUser(operatorId);
        role.setDeleted(0L);

        int rows = adminRoleMapper.insert(role);
        if (rows != 1 || role.getId() == null) {
            throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "新增角色失败");
        }

        return IdResponse.of(role.getId());
    }

    /**
     * 查询权限树。
     *
     * 业务流程：
     * 1. 查询所有启用权限。
     * 2. 转成 PermissionTreeVO。
     * 3. 根据 parentId 组装树。
     *
     * @return 权限树
     */
    @Override
    public List<PermissionTreeVO> listPermissionTree() {
        LambdaQueryWrapper<AdminPermission> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminPermission::getDeleted, 0L);
        queryWrapper.eq(AdminPermission::getPermissionStatus, STATUS_ENABLED);
        queryWrapper.orderByAsc(AdminPermission::getParentId);
        queryWrapper.orderByAsc(AdminPermission::getSortNo);
        queryWrapper.orderByAsc(AdminPermission::getId);

        List<AdminPermission> permissions = adminPermissionMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(permissions)) {
            return List.of();
        }

        Map<Long, PermissionTreeVO> nodeMap = new LinkedHashMap<>();
        for (AdminPermission permission : permissions) {
            nodeMap.put(permission.getId(), toPermissionTreeVO(permission));
        }

        List<PermissionTreeVO> roots = new ArrayList<>();

        for (AdminPermission permission : permissions) {
            PermissionTreeVO currentNode = nodeMap.get(permission.getId());
            Long parentId = permission.getParentId();

            if (parentId == null || Long.valueOf(0L).equals(parentId)) {
                roots.add(currentNode);
                continue;
            }

            PermissionTreeVO parentNode = nodeMap.get(parentId);
            if (parentNode == null) {
                roots.add(currentNode);
            } else {
                parentNode.getChildren().add(currentNode);
            }
        }

        return roots;
    }

    /**
     * 给角色分配权限。
     *
     * 业务流程：
     * 1. 校验当前登录管理员。
     * 2. 校验角色存在。
     * 3. 禁止修改 SUPER_ADMIN 角色权限。
     * 4. 校验权限存在且启用。
     * 5. 逻辑删除旧权限绑定。
     * 6. 插入新权限绑定。
     * 7. 清理拥有该角色的所有管理员权限缓存。
     *
     * @param roleId 角色 ID
     * @param request 权限分配请求
     * @return true 表示分配成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateRolePermissions(Long roleId, RolePermissionUpdateRequest request) {
        AdminUser currentAdmin = getCurrentEnabledAdmin();

        Long operatorId = currentAdmin.getId();

        checkPositiveId(roleId, "角色ID不合法");

        AdminRole role = getExistingRole(roleId);

        if (SUPER_ADMIN_ROLE_CODE.equals(role.getRoleCode())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能修改超级管理员角色权限");
        }

        List<Long> permissionIds = normalizeAllowEmptyIds(request.getPermissionIds(), "权限ID不合法");
        List<AdminPermission> permissions = checkAndGetEnabledPermissions(permissionIds);

        logicalDeleteRolePermissions(roleId, operatorId);
        insertRolePermissions(roleId, permissions, operatorId);

        clearPermissionCacheByRoleId(roleId);

        return Boolean.TRUE;
    }

    /**
     * 获取当前登录且启用的后台管理员。
     *
     * @return 当前管理员
     */
    private AdminUser getCurrentEnabledAdmin() {
        Object loginId = StpKit.ADMIN.getLoginId();
        if (loginId == null) {
            throw new BusinessException(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
        }

        Long currentAdminId = Long.valueOf(loginId.toString());
        AdminUser currentAdmin = adminUserMapper.selectById(currentAdminId);

        if (currentAdmin == null || isDeleted(currentAdmin.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "当前管理员不存在");
        }

        if (!STATUS_ENABLED.equals(currentAdmin.getAdminStatus())) {
            throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "当前管理员账号已禁用");
        }

        return currentAdmin;
    }

    /**
     * 查询并校验管理员存在。
     *
     * @param adminId 管理员 ID
     * @return 管理员
     */
    private AdminUser getExistingAdmin(Long adminId) {
        AdminUser adminUser = adminUserMapper.selectById(adminId);
        if (adminUser == null || isDeleted(adminUser.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "管理员不存在");
        }
        return adminUser;
    }

    /**
     * 查询并校验角色存在。
     *
     * @param roleId 角色 ID
     * @return 角色
     */
    private AdminRole getExistingRole(Long roleId) {
        AdminRole role = adminRoleMapper.selectById(roleId);
        if (role == null || isDeleted(role.getDeleted())) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "角色不存在");
        }
        return role;
    }

    /**
     * 校验用户名不存在。
     *
     * @param username 用户名
     */
    private void checkUsernameNotExists(String username) {
        AdminUser exists = adminUserMapper.selectByUsername(username);
        if (exists != null) {
            throw new BusinessException(ErrorCodeEnum.DATA_EXISTS, "管理员用户名已存在");
        }
    }

    /**
     * 校验角色编码不存在。
     *
     * @param roleCode 角色编码
     */
    private void checkRoleCodeNotExists(String roleCode) {
        LambdaQueryWrapper<AdminRole> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminRole::getRoleCode, roleCode);
        queryWrapper.eq(AdminRole::getDeleted, 0L);
        queryWrapper.last("LIMIT 1");

        AdminRole exists = adminRoleMapper.selectOne(queryWrapper);
        if (exists != null) {
            throw new BusinessException(ErrorCodeEnum.DATA_EXISTS, "角色编码已存在");
        }
    }

    /**
     * 校验并查询启用角色。
     *
     * @param roleIds 角色 ID 列表
     * @param forbidSuperAdminRole 是否禁止 SUPER_ADMIN 角色
     * @return 启用角色列表
     */
    private List<AdminRole> checkAndGetEnabledRoles(List<Long> roleIds, boolean forbidSuperAdminRole) {
        if (CollectionUtils.isEmpty(roleIds)) {
            return List.of();
        }

        LambdaQueryWrapper<AdminRole> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(AdminRole::getId, roleIds);
        queryWrapper.eq(AdminRole::getDeleted, 0L);
        queryWrapper.eq(AdminRole::getRoleStatus, STATUS_ENABLED);

        List<AdminRole> roles = adminRoleMapper.selectList(queryWrapper);

        if (roles.size() != roleIds.size()) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "角色不存在或已被禁用");
        }

        Set<Long> foundRoleIds = roles.stream()
                .map(AdminRole::getId)
                .collect(Collectors.toSet());

        for (Long roleId : roleIds) {
            if (!foundRoleIds.contains(roleId)) {
                throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "角色不存在或已被禁用");
            }
        }

        if (forbidSuperAdminRole) {
            for (AdminRole role : roles) {
                if (SUPER_ADMIN_ROLE_CODE.equals(role.getRoleCode())) {
                    throw new BusinessException(ErrorCodeEnum.FORBIDDEN, "不能分配超级管理员角色");
                }
            }
        }

        return roles;
    }

    /**
     * 校验并查询启用权限。
     *
     * @param permissionIds 权限 ID 列表
     * @return 启用权限列表
     */
    private List<AdminPermission> checkAndGetEnabledPermissions(List<Long> permissionIds) {
        if (CollectionUtils.isEmpty(permissionIds)) {
            return List.of();
        }

        LambdaQueryWrapper<AdminPermission> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(AdminPermission::getId, permissionIds);
        queryWrapper.eq(AdminPermission::getDeleted, 0L);
        queryWrapper.eq(AdminPermission::getPermissionStatus, STATUS_ENABLED);

        List<AdminPermission> permissions = adminPermissionMapper.selectList(queryWrapper);

        if (permissions.size() != permissionIds.size()) {
            throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "权限不存在或已被禁用");
        }

        Set<Long> foundPermissionIds = permissions.stream()
                .map(AdminPermission::getId)
                .collect(Collectors.toSet());

        for (Long permissionId : permissionIds) {
            if (!foundPermissionIds.contains(permissionId)) {
                throw new BusinessException(ErrorCodeEnum.DATA_NOT_FOUND, "权限不存在或已被禁用");
            }
        }

        return permissions;
    }

    /**
     * 逻辑删除管理员旧角色绑定。
     *
     * 说明：
     * deleted 设置为 id，而不是 UNIX_TIMESTAMP()。
     * 原因是你的唯一索引包含 deleted，用 id 可以避免同一秒重复操作导致唯一键冲突。
     *
     * @param adminId 管理员 ID
     * @param operatorId 操作人 ID
     */
    private void logicalDeleteAdminRoles(Long adminId, Long operatorId) {
        UpdateWrapper<AdminUserRole> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("admin_user_id", adminId);
        updateWrapper.eq("deleted", 0);
        updateWrapper.setSql("deleted = id");
        updateWrapper.set("update_time", LocalDateTime.now());
        updateWrapper.set("update_user", operatorId);

        adminUserRoleMapper.update(null, updateWrapper);
    }

    /**
     * 逻辑删除角色旧权限绑定。
     *
     * @param roleId 角色 ID
     * @param operatorId 操作人 ID
     */
    private void logicalDeleteRolePermissions(Long roleId, Long operatorId) {
        UpdateWrapper<AdminRolePermission> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("role_id", roleId);
        updateWrapper.eq("deleted", 0);
        updateWrapper.setSql("deleted = id");
        updateWrapper.set("update_time", LocalDateTime.now());
        updateWrapper.set("update_user", operatorId);

        adminRolePermissionMapper.update(null, updateWrapper);
    }

    /**
     * 插入管理员角色绑定。
     *
     * @param adminUserId 管理员 ID
     * @param roles 角色列表
     * @param operatorId 操作人 ID
     */
    private void insertAdminUserRoles(Long adminUserId, List<AdminRole> roles, Long operatorId) {
        if (CollectionUtils.isEmpty(roles)) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (AdminRole role : roles) {
            AdminUserRole relation = new AdminUserRole();
            relation.setAdminUserId(adminUserId);
            relation.setRoleId(role.getId());
            relation.setCreateTime(now);
            relation.setUpdateTime(now);
            relation.setCreateUser(operatorId);
            relation.setUpdateUser(operatorId);
            relation.setDeleted(0L);

            int rows = adminUserRoleMapper.insert(relation);
            if (rows != 1) {
                throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "绑定管理员角色失败");
            }
        }
    }

    /**
     * 插入角色权限绑定。
     *
     * @param roleId 角色 ID
     * @param permissions 权限列表
     * @param operatorId 操作人 ID
     */
    private void insertRolePermissions(Long roleId, List<AdminPermission> permissions, Long operatorId) {
        if (CollectionUtils.isEmpty(permissions)) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        for (AdminPermission permission : permissions) {
            AdminRolePermission relation = new AdminRolePermission();
            relation.setRoleId(roleId);
            relation.setPermissionId(permission.getId());
            relation.setCreateTime(now);
            relation.setUpdateTime(now);
            relation.setCreateUser(operatorId);
            relation.setUpdateUser(operatorId);
            relation.setDeleted(0L);

            int rows = adminRolePermissionMapper.insert(relation);
            if (rows != 1) {
                throw new BusinessException(ErrorCodeEnum.SYSTEM_ERROR, "绑定角色权限失败");
            }
        }
    }

    /**
     * 根据角色 ID 清理所有相关管理员权限缓存。
     *
     * @param roleId 角色 ID
     */
    private void clearPermissionCacheByRoleId(Long roleId) {
        LambdaQueryWrapper<AdminUserRole> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.select(AdminUserRole::getAdminUserId);
        queryWrapper.eq(AdminUserRole::getRoleId, roleId);
        queryWrapper.eq(AdminUserRole::getDeleted, 0L);

        List<AdminUserRole> relations = adminUserRoleMapper.selectList(queryWrapper);
        if (CollectionUtils.isEmpty(relations)) {
            return;
        }

        relations.stream()
                .map(AdminUserRole::getAdminUserId)
                .filter(id -> id != null)
                .distinct()
                .forEach(adminPermissionQueryService::clearPermissionCache);
    }

    /**
     * 规范化必填 ID 列表。
     *
     * @param ids ID 列表
     * @param message 错误信息
     * @return 去重后的 ID 列表
     */
    private List<Long> normalizeRequiredIds(List<Long> ids, String message) {
        if (CollectionUtils.isEmpty(ids)) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }

        return normalizeAllowEmptyIds(ids, message);
    }

    /**
     * 规范化允许为空的 ID 列表。
     *
     * @param ids ID 列表
     * @param message 错误信息
     * @return 去重后的 ID 列表
     */
    private List<Long> normalizeAllowEmptyIds(List<Long> ids, String message) {
        if (ids == null) {
            return List.of();
        }

        if (ids.isEmpty()) {
            return List.of();
        }

        for (Long id : ids) {
            if (id == null || id <= 0) {
                throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
            }
        }

        Set<Long> distinctIds = new LinkedHashSet<>(ids);
        if (distinctIds.size() != ids.size()) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "ID 不能重复");
        }

        return new ArrayList<>(distinctIds);
    }

    /**
     * 校验 ID 必须为正数。
     *
     * @param id ID
     * @param message 错误信息
     */
    private void checkPositiveId(Long id, String message) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, message);
        }
    }

    /**
     * 转换管理员 VO。
     *
     * @param adminUser 管理员实体
     * @return 管理员 VO
     */
    private AdminVO toAdminVO(AdminUser adminUser) {
        AdminVO vo = new AdminVO();
        vo.setAdminId(adminUser.getId());
        vo.setUsername(adminUser.getUsername());
        vo.setRealName(adminUser.getRealName());
        vo.setPhone(maskPhone(adminUser.getPhone()));
        vo.setAdminStatus(adminUser.getAdminStatus());
        vo.setSuperAdminFlag(adminUser.getSuperAdminFlag());
        return vo;
    }

    /**
     * 转换角色 VO。
     *
     * @param role 角色实体
     * @return 角色 VO
     */
    private RoleVO toRoleVO(AdminRole role) {
        RoleVO vo = new RoleVO();
        vo.setRoleId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setRoleStatus(role.getRoleStatus());
        return vo;
    }

    /**
     * 转换权限树 VO。
     *
     * @param permission 权限实体
     * @return 权限树节点
     */
    private PermissionTreeVO toPermissionTreeVO(AdminPermission permission) {
        PermissionTreeVO vo = new PermissionTreeVO();
        vo.setPermissionId(permission.getId());
        vo.setPermissionCode(permission.getPermissionCode());
        vo.setPermissionName(permission.getPermissionName());
        vo.setPermissionType(permission.getPermissionType());
        return vo;
    }

    /**
     * 手机号脱敏。
     *
     * @param phone 原手机号
     * @return 脱敏手机号
     */
    private String maskPhone(String phone) {
        if (!StringUtils.hasText(phone)) {
            return phone;
        }

        String trimmedPhone = phone.trim();
        if (trimmedPhone.length() == 11) {
            return trimmedPhone.substring(0, 3) + "****" + trimmedPhone.substring(7);
        }

        return trimmedPhone;
    }

    /**
     * 字符串去除前后空格。
     *
     * @param value 原字符串
     * @return 处理后的字符串
     */
    private String trim(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    /**
     * 判断是否超级管理员。
     *
     * @param adminUser 管理员
     * @return true 表示超级管理员
     */
    private boolean isSuperAdmin(AdminUser adminUser) {
        return adminUser != null && SUPER_ADMIN_FLAG_YES.equals(adminUser.getSuperAdminFlag());
    }

    /**
     * 判断逻辑删除字段是否表示已删除。
     *
     * @param deleted 逻辑删除字段
     * @return true 表示已删除
     */
    private boolean isDeleted(Long deleted) {
        return deleted != null && !Long.valueOf(0L).equals(deleted);
    }

    /**
     * 将分页参数安全转换为 Long。
     *
     * 兼容 DTO 中 pageNo/pageSize 是 Integer 或 Long 的情况。
     *
     * @param value 原始值
     * @param defaultValue 默认值
     * @return Long 值
     */
    private Long toLongOrDefault(Object value, Long defaultValue) {
        if (value == null) {
            return defaultValue;
        }

        if (value instanceof Number number) {
            return number.longValue();
        }

        return Long.valueOf(value.toString());
    }
}