package com.campus.runner.modules.log.service.impl;

import com.campus.runner.modules.log.entity.LoginLog;
import com.campus.runner.modules.log.mapper.LoginLogMapper;
import com.campus.runner.modules.log.service.LoginLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 登录日志服务实现类。
 *
 * 企业级说明：
 * 1. 登录日志使用独立事务。
 * 2. 登录日志失败不应该影响主登录流程。
 * 3. 登录成功和失败都应该记录日志。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LoginLogServiceImpl implements LoginLogService {

    private final LoginLogMapper loginLogMapper;

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void recordLoginLog(Integer loginUserType,
                               Long loginUserId,
                               String loginAccount,
                               String loginIp,
                               String loginDevice,
                               String userAgent,
                               Integer loginStatus,
                               String failReason) {
        try {
            LoginLog loginLog = new LoginLog();

            loginLog.setLoginUserType(loginUserType);
            loginLog.setLoginUserId(loginUserId);
            loginLog.setLoginAccount(loginAccount);
            loginLog.setLoginIp(loginIp);
            loginLog.setLoginDevice(loginDevice);
            loginLog.setUserAgent(userAgent);
            loginLog.setLoginStatus(loginStatus);
            loginLog.setFailReason(failReason);
            loginLog.setLoginTime(LocalDateTime.now());

            /*
             * 如果你项目里 TraceIdFilter 使用 MDC 保存 traceId，
             * 这里可以自动写入链路追踪 ID。
             */
            loginLog.setTraceId(MDC.get("traceId"));

            /*
             * 你的 deleted 字段是 NOT NULL。
             * 为了避免数据库没有默认值时报错，这里显式写 0。
             */
            loginLog.setDeleted(0L);

            loginLogMapper.insert(loginLog);
        } catch (Exception ex) {
            /*
             * 登录日志保存失败不能影响登录主流程。
             */
            log.error("保存登录日志失败：loginAccount={}, loginStatus={}",
                    loginAccount, loginStatus, ex);
        }
    }
}