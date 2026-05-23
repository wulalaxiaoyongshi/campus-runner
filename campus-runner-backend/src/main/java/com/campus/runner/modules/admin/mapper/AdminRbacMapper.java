package com.campus.runner.modules.admin.mapper;

import com.campus.runner.modules.admin.dto.AdminPageQueryDTO;
import com.campus.runner.modules.admin.vo.AdminVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Admin RBAC Mapper。
 *
 * 作用：
 * 1. 负责 AdminRBAC 模块的数据访问。
 * 2. 当前接口负责管理员分页查询。
 * 3. 后续角色、权限相关接口也可以继续放在这个 Mapper 中。
 */
@Mapper
public interface AdminRbacMapper {

    /**
     * 统计管理员总数。
     *
     * 业务含义：
     * 根据 username、adminStatus 等查询条件统计管理员数量。
     *
     * @param queryDTO 查询条件
     * @return 总条数
     */
    Long countAdminPage(@Param("query") AdminPageQueryDTO queryDTO);

    /**
     * 分页查询管理员列表。
     *
     * 业务含义：
     * 根据 username、adminStatus 等查询条件分页查询管理员列表。
     *
     * @param queryDTO 查询条件
     * @param offset 分页偏移量
     * @param pageSize 每页条数
     * @return 管理员列表
     */
    List<AdminVO> selectAdminPage(@Param("query") AdminPageQueryDTO queryDTO,
                                  @Param("offset") Long offset,
                                  @Param("pageSize") Long pageSize);
}