package com.campus.runner.modules.user.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.user.dto.AdminUserPageQueryDTO;
import com.campus.runner.modules.user.dto.AdminUserStatusUpdateDTO;
import com.campus.runner.modules.user.vo.AdminUserDetailVO;
import com.campus.runner.modules.user.vo.AdminUserPageVO;

/**
 * 后台用户管理服务。
 */
public interface AdminUserService {

    /**
     * 分页查询小程序用户。
     *
     * @param queryDTO 查询参数
     * @return 用户分页数据
     */
    PageResult<AdminUserPageVO> pageUsers(AdminUserPageQueryDTO queryDTO);

    /**
     * 查询用户详情。
     *
     * @param userId 用户 ID
     * @return 用户详情
     */
    AdminUserDetailVO getUserDetail(Long userId);

    /**
     * 修改用户状态。
     *
     * @param userId    用户 ID
     * @param updateDTO 修改参数
     * @return 修改后的用户详情
     */
    AdminUserDetailVO updateUserStatus(Long userId, AdminUserStatusUpdateDTO updateDTO);
}