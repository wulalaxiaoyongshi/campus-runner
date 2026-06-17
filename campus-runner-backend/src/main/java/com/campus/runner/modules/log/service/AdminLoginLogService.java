package com.campus.runner.modules.log.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.log.dto.AdminLoginLogPageQueryDTO;
import com.campus.runner.modules.log.vo.AdminLoginLogPageVO;

/**
 * 管理端登录日志服务。
 */
public interface AdminLoginLogService {

    /**
     * 分页查询登录日志。
     */
    PageResult<AdminLoginLogPageVO> pageLoginLogs(
            AdminLoginLogPageQueryDTO queryDTO
    );
}