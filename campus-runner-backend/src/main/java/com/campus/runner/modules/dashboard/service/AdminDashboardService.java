package com.campus.runner.modules.dashboard.service;

import com.campus.runner.modules.dashboard.vo.AdminDashboardOverviewVO;

/**
 * 管理端工作台服务。
 */
public interface AdminDashboardService {

    /**
     * 查询当前管理员数据范围内的工作台概览。
     *
     * 普通管理员：
     * 查询所属学校、校区。
     *
     * 超级管理员：
     * 查询全平台。
     */
    AdminDashboardOverviewVO getOverview();
}