package com.campus.runner.modules.order.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.order.dto.AdminPlatformIncomePageQueryDTO;
import com.campus.runner.modules.order.vo.AdminPlatformIncomePageVO;

/**
 * 管理端平台收入服务。
 */
public interface AdminPlatformIncomeService {

    /**
     * 分页查询平台收入流水。
     */
    PageResult<AdminPlatformIncomePageVO> pagePlatformIncomes(
            AdminPlatformIncomePageQueryDTO queryDTO
    );
}