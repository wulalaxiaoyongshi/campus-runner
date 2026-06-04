package com.campus.runner.modules.log.service;

import com.campus.runner.modules.admin.entity.AdminUser;

/**
 * 管理员操作日志服务。
 */
public interface AdminOperationLogService {

    /**
     * 记录成功操作日志。
     */
    void recordSuccess(AdminUser adminUser,
                       String moduleName,
                       String operationType,
                       Long bizId,
                       String bizNo,
                       String requestParam,
                       String responseResult);
}