package com.campus.runner.modules.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.admin.entity.AdminRolePermission;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色-权限关联 Mapper。
 */
@Mapper
public interface AdminRolePermissionMapper extends BaseMapper<AdminRolePermission> {

    /**
     * 逻辑删除某个角色的旧权限绑定。
     *
     * @param roleId 角色 ID
     * @param operatorId 操作人 ID
     * @return 影响行数
     */
    int logicalDeleteByRoleId(@Param("roleId") Long roleId,
                              @Param("operatorId") Long operatorId);

    /**
     * 批量插入角色权限关联。
     *
     * @param list 角色权限关联列表
     * @return 影响行数
     */
    int batchInsert(@Param("list") List<AdminRolePermission> list);
}