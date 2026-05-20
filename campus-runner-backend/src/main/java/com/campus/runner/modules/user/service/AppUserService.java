package com.campus.runner.modules.user.service;

import com.campus.runner.modules.user.vo.AppUserMeVO;

/**
 * 小程序用户服务。
 */
public interface AppUserService {

    /**
     * 获取当前小程序用户信息。
     *
     * @return 当前用户信息
     */
    AppUserMeVO getCurrentUser();

    /**
     * 修改当前登录用户信息。
     *
     * @param updateDTO 修改参数
     * @return 修改后的用户信息
     */
    AppUserMeVO updateCurrentUser(com.campus.runner.modules.user.dto.AppUserUpdateDTO updateDTO);
}