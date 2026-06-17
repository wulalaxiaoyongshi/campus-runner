package com.campus.runner.modules.log.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.log.dto.AdminAuditLogPageQueryDTO;
import com.campus.runner.modules.log.vo.AdminAuditLogPageVO;

/**
 * 管理端审计日志服务。
 */
public interface AdminAuditLogService {

    /**
     * 分页查询管理员操作日志。
     */
    PageResult<AdminAuditLogPageVO> pageAuditLogs(
            AdminAuditLogPageQueryDTO queryDTO
    );
}