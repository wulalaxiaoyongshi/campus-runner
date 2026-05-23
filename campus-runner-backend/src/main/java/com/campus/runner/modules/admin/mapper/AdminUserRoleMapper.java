package com.campus.runner.modules.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.admin.entity.AdminUserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 管理员-角色关联 Mapper。
 *
 * 作用：
 * 1. 负责 admin_user_role 表的数据访问。
 * 2. 新增管理员时批量绑定角色。
 */
@Mapper
public interface AdminUserRoleMapper extends BaseMapper<AdminUserRole> {

    /**
     * 批量插入管理员角色关联。
     *
     * 业务含义：
     * 新增管理员时，如果传入 roleIds，则一次性插入管理员与角色的绑定关系。
     *
     * @param list 管理员角色关联列表
     * @return 影响行数
     */
    int batchInsert(@Param("list") List<AdminUserRole> list);

    /**
     * 逻辑删除某个管理员的旧角色绑定。
     *
     * @param adminUserId 管理员 ID
     * @param operatorId 操作人 ID
     * @return 影响行数
     */
    int logicalDeleteByAdminUserId(@Param("adminUserId") Long adminUserId,
                                   @Param("operatorId") Long operatorId);

    /**
     * 根据角色 ID 查询绑定了该角色的管理员 ID。
     *
     * @param roleId 角色 ID
     * @return 管理员 ID 列表
     */
    List<Long> selectAdminIdsByRoleId(@Param("roleId") Long roleId);
}