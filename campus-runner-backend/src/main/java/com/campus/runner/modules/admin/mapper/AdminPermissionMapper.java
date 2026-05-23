package com.campus.runner.modules.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.admin.entity.AdminPermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 后台权限 Mapper。
 */
@Mapper
public interface AdminPermissionMapper extends BaseMapper<AdminPermission> {

    /**
     * 查询启用权限列表。
     *
     * 业务含义：
     * 用于构建权限树。
     *
     * @return 启用权限列表
     */
    List<AdminPermission> selectEnabledPermissions();

    /**
     * 根据权限 ID 列表查询启用权限。
     *
     * @param permissionIds 权限 ID 列表
     * @return 启用权限列表
     */
    List<AdminPermission> selectEnabledPermissionsByIds(@Param("permissionIds") List<Long> permissionIds);
}