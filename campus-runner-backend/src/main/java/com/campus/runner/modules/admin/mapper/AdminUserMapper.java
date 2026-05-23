package com.campus.runner.modules.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.admin.entity.AdminUser;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台管理员 Mapper。
 */
@Mapper
public interface AdminUserMapper extends BaseMapper<AdminUser> {

    /**
     * 根据用户名查询管理员。
     *
     * @param username 管理员用户名
     * @return 管理员信息
     */
    AdminUser selectByUsername(@Param("username") String username);

    /**
     * 查询管理员角色编码。
     *
     * @param adminId 管理员 ID
     * @return 角色编码集合
     */
    List<String> selectRoleCodesByAdminId(@Param("adminId") Long adminId);

    /**
     * 查询管理员权限编码。
     *
     * @param adminId 管理员 ID
     * @return 权限编码集合
     */
    List<String> selectPermissionCodesByAdminId(@Param("adminId") Long adminId);

    /**
     * 更新管理员最后登录信息。
     *
     * @param adminUserId       管理员 ID
     * @param lastLoginTime 最后登录时间
     * @param lastLoginIp   最后登录 IP
     * @return 影响行数
     */
    int updateLastLoginInfo(@Param("adminUserId") Long adminUserId,
                            @Param("lastLoginTime") LocalDateTime lastLoginTime,
                            @Param("lastLoginIp") String lastLoginIp);
}