package com.campus.runner.modules.log.service.impl;

import com.campus.runner.common.context.TraceIdContext;
import com.campus.runner.common.utils.IpUtils;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.log.entity.AdminOperationLog;
import com.campus.runner.modules.log.mapper.AdminOperationLogMapper;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

/**
 * 管理员操作日志服务实现。
 */
@Service
@RequiredArgsConstructor
public class AdminOperationLogServiceImpl implements AdminOperationLogService {

    private static final int MAX_TEXT_LENGTH = 1000;

    private final AdminOperationLogMapper adminOperationLogMapper;

    @Override
    public void recordSuccess(AdminUser adminUser,
                              String moduleName,
                              String operationType,
                              Long bizId,
                              String bizNo,
                              String requestParam,
                              String responseResult) {
        if (adminUser == null || adminUser.getId() == null) {
            return;
        }

        HttpServletRequest request = getCurrentRequest();
        LocalDateTime now = LocalDateTime.now();

        AdminOperationLog log = new AdminOperationLog();
        log.setSchoolId(adminUser.getSchoolId() == null ? 1L : adminUser.getSchoolId());
        log.setCampusId(adminUser.getCampusId() == null ? 1L : adminUser.getCampusId());
        log.setAdminId(adminUser.getId());
        log.setAdminUsername(adminUser.getUsername());
        log.setModuleName(moduleName);
        log.setOperationType(operationType);
        log.setBizId(bizId);
        log.setBizNo(bizNo);
        log.setRequestMethod(request == null ? null : request.getMethod());
        log.setRequestUri(request == null ? null : request.getRequestURI());
        log.setRequestIp(request == null ? null : IpUtils.getClientIp(request));
        log.setRequestParam(truncate(requestParam));
        log.setResponseResult(truncate(responseResult));
        log.setSuccessFlag(1);
        log.setErrorMsg(null);
        log.setTraceId(TraceIdContext.getTraceId());
        log.setOperationTime(now);
        log.setCreateTime(now);
        log.setUpdateTime(now);
        log.setCreateUser(adminUser.getId());
        log.setUpdateUser(adminUser.getId());
        log.setDeleted(0L);

        adminOperationLogMapper.insert(log);
    }

    private HttpServletRequest getCurrentRequest() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        return attributes.getRequest();
    }

    private String truncate(String value) {
        if (value == null) {
            return null;
        }

        if (value.length() <= MAX_TEXT_LENGTH) {
            return value;
        }

        return value.substring(0, MAX_TEXT_LENGTH);
    }
}