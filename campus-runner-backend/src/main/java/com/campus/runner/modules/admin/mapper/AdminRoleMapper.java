package com.campus.runner.modules.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.runner.modules.admin.entity.AdminRole;
import com.campus.runner.modules.admin.vo.RoleVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 后台角色 Mapper。
 *
 * 作用：
 * 1. 负责 admin_role 表的数据访问。
 * 2. 新增管理员时，用于校验角色是否存在且启用。
 */
@Mapper
public interface AdminRoleMapper extends BaseMapper<AdminRole> {

    /**
     * 根据角色 ID 列表查询启用角色。
     *
     * 业务含义：
     * 1. 只查询 deleted = 0 的角色。
     * 2. 只查询 role_status = 1 的启用角色。
     * 3. 新增管理员绑定角色前必须先校验角色合法性。
     *
     * @param roleIds 角色 ID 列表
     * @return 启用角色列表
     */
    List<AdminRole> selectEnabledRolesByIds(@Param("roleIds") List<Long> roleIds);

    /**
     * 查询所有未删除角色列表。
     *
     * @return 角色列表
     */
    List<RoleVO> selectRoleList();

    /**
     * 根据角色编码查询未删除角色。
     *
     * @param roleCode 角色编码
     * @return 角色
     */
    AdminRole selectByRoleCode(@Param("roleCode") String roleCode);
}