package com.campus.runner.modules.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.context.TraceIdContext;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.utils.IpUtils;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.monitor.dto.AlertAcknowledgeRequest;
import com.campus.runner.modules.monitor.dto.AlertResolveRequest;
import com.campus.runner.modules.monitor.dto.BusinessAlertPageQueryDTO;
import com.campus.runner.modules.monitor.entity.AlertHandleRecord;
import com.campus.runner.modules.monitor.entity.BusinessAlert;
import com.campus.runner.modules.monitor.enums.AlertHandleTypeEnum;
import com.campus.runner.modules.monitor.enums.AlertLevelEnum;
import com.campus.runner.modules.monitor.enums.AlertStatusEnum;
import com.campus.runner.modules.monitor.enums.AlertTypeEnum;
import com.campus.runner.modules.monitor.mapper.AlertHandleRecordMapper;
import com.campus.runner.modules.monitor.mapper.BusinessAlertMapper;
import com.campus.runner.modules.monitor.service.AdminMonitorService;
import com.campus.runner.modules.monitor.vo.AdminMonitorOverviewVO;
import com.campus.runner.modules.monitor.vo.AlertHandleRecordVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertDetailVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertHandleResultVO;
import com.campus.runner.modules.monitor.vo.BusinessAlertPageVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 管理端监控告警服务实现。
 *
 * 本类负责：
 * 1. 管理员身份校验；
 * 2. 学校、校区数据范围隔离；
 * 3. 业务告警分页查询；
 * 4. 告警详情查询；
 * 5. 告警确认；
 * 6. 告警解决；
 * 7. 幂等防重；
 * 8. 乐观锁防并发；
 * 9. 告警处理记录；
 * 10. 管理员操作日志。
 *
 * 企业级约束：
 * 1. 不调用订单、提现、投诉等其他模块 Service。
 * 2. 只查询自身模块表和必要的 admin_user。
 * 3. 写操作必须开启事务。
 * 4. 写操作必须校验状态机。
 * 5. 写操作必须写处理记录和操作日志。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminMonitorServiceImpl implements AdminMonitorService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private static final long MAX_PAGE_SIZE = 100L;

    private static final String ACK_KEY_PREFIX =
            "ADMIN:MONITOR:ALERT:ACK:";

    private static final String RESOLVE_KEY_PREFIX =
            "ADMIN:MONITOR:ALERT:RESOLVE:";

    private static final String ACK_OPERATION =
            "ADMIN_MONITOR_ALERT_ACKNOWLEDGE";

    private static final String RESOLVE_OPERATION =
            "ADMIN_MONITOR_ALERT_RESOLVE";

    private static final String MODULE_NAME =
            "监控告警";

    private static final String OPERATION_ACK =
            "确认告警";

    private static final String OPERATION_RESOLVE =
            "解决告警";

    private final BusinessAlertMapper businessAlertMapper;

    private final AlertHandleRecordMapper alertHandleRecordMapper;

    private final AdminUserMapper adminUserMapper;

    private final IdempotentService idempotentService;

    private final AdminOperationLogService adminOperationLogService;

    private final ObjectMapper objectMapper;

    /**
     * 业务时区。
     *
     * 用于“今日新增告警”等统计。
     */
    @Value("${campus-runner.business-time-zone:Asia/Shanghai}")
    private String businessTimeZone;

    // =========================================================
    // 1. 监控概览
    // =========================================================

    @Override
    public AdminMonitorOverviewVO getOverview() {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        MonitorDataScope dataScope =
                resolveDataScope(currentAdmin);

        ZoneId zoneId =
                resolveBusinessZone();

        LocalDate today =
                LocalDate.now(zoneId);

        LocalDateTime todayStart =
                today.atStartOfDay();

        LocalDateTime tomorrowStart =
                today.plusDays(1).atStartOfDay();

        return AdminMonitorOverviewVO.builder()
                .totalAlertCount(
                        countAlerts(dataScope, null, null, null, null, null)
                )
                .newAlertCount(
                        countAlerts(dataScope, AlertStatusEnum.NEW.getCode(), null, null, null, null)
                )
                .acknowledgedAlertCount(
                        countAlerts(dataScope, AlertStatusEnum.ACKNOWLEDGED.getCode(), null, null, null, null)
                )
                .resolvedAlertCount(
                        countAlerts(dataScope, AlertStatusEnum.RESOLVED.getCode(), null, null, null, null)
                )
                .ignoredAlertCount(
                        countAlerts(dataScope, AlertStatusEnum.IGNORED.getCode(), null, null, null, null)
                )
                .unresolvedAlertCount(
                        countUnresolvedAlerts(dataScope)
                )
                .todayNewAlertCount(
                        countAlerts(dataScope, null, null, null, todayStart, tomorrowStart)
                )
                .seriousAlertCount(
                        countAlerts(dataScope, null, AlertLevelEnum.SERIOUS.getCode(), null, null, null)
                )
                .urgentAlertCount(
                        countAlerts(dataScope, null, AlertLevelEnum.URGENT.getCode(), null, null, null)
                )
                .orderTimeoutAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.ORDER_TIMEOUT.getCode(), null, null)
                )
                .paymentExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.PAYMENT_EXCEPTION.getCode(), null, null)
                )
                .withdrawExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.WITHDRAW_EXCEPTION.getCode(), null, null)
                )
                .complaintBacklogAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.COMPLAINT_BACKLOG.getCode(), null, null)
                )
                .idempotentExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.IDEMPOTENT_EXCEPTION.getCode(), null, null)
                )
                .systemExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.SYSTEM_EXCEPTION.getCode(), null, null)
                )
                .aiExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.AI_EXCEPTION.getCode(), null, null)
                )
                .riskExceptionAlertCount(
                        countAlerts(dataScope, null, null, AlertTypeEnum.RISK_EXCEPTION.getCode(), null, null)
                )
                .build();
    }

    // =========================================================
    // 2. 告警分页
    // =========================================================

    @Override
    public PageResult<BusinessAlertPageVO> pageAlerts(
            BusinessAlertPageQueryDTO queryDTO) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        MonitorDataScope dataScope =
                resolveDataScope(currentAdmin);

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<BusinessAlert> wrapper =
                new LambdaQueryWrapper<>();

        applyDataScope(wrapper, dataScope);

        if (queryDTO.getAlertStatus() != null) {
            wrapper.eq(
                    BusinessAlert::getAlertStatus,
                    queryDTO.getAlertStatus()
            );
        }

        if (queryDTO.getAlertLevel() != null) {
            wrapper.eq(
                    BusinessAlert::getAlertLevel,
                    queryDTO.getAlertLevel()
            );
        }

        if (queryDTO.getAlertType() != null) {
            wrapper.eq(
                    BusinessAlert::getAlertType,
                    queryDTO.getAlertType()
            );
        }

        if (StringUtils.hasText(queryDTO.getBizType())) {
            wrapper.eq(
                    BusinessAlert::getBizType,
                    queryDTO.getBizType()
            );
        }

        if (StringUtils.hasText(queryDTO.getBizNo())) {
            wrapper.eq(
                    BusinessAlert::getBizNo,
                    queryDTO.getBizNo()
            );
        }

        if (Boolean.TRUE.equals(queryDTO.getOnlyUnresolved())) {
            wrapper.in(
                    BusinessAlert::getAlertStatus,
                    AlertStatusEnum.NEW.getCode(),
                    AlertStatusEnum.ACKNOWLEDGED.getCode()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    BusinessAlert::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    BusinessAlert::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        if (StringUtils.hasText(queryDTO.getKeyword())) {
            String keyword =
                    queryDTO.getKeyword();

            wrapper.and(item -> item
                    .like(
                            BusinessAlert::getAlertNo,
                            keyword
                    )
                    .or()
                    .like(
                            BusinessAlert::getAlertTitle,
                            keyword
                    )
                    .or()
                    .like(
                            BusinessAlert::getAlertContent,
                            keyword
                    )
                    .or()
                    .like(
                            BusinessAlert::getBizNo,
                            keyword
                    )
            );
        }

        /*
         * 排序原则：
         * 1. 未处理优先；
         * 2. 级别高优先；
         * 3. 最近触发时间新优先；
         * 4. ID 大优先。
         */
        wrapper.orderByAsc(
                BusinessAlert::getAlertStatus
        );

        wrapper.orderByDesc(
                BusinessAlert::getAlertLevel
        );

        wrapper.orderByDesc(
                BusinessAlert::getLastTriggerTime
        );

        wrapper.orderByDesc(
                BusinessAlert::getId
        );

        Page<BusinessAlert> page =
                businessAlertMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<BusinessAlertPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 3. 告警详情
    // =========================================================

    @Override
    public BusinessAlertDetailVO getAlertDetail(
            Long alertId) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        MonitorDataScope dataScope =
                resolveDataScope(currentAdmin);

        BusinessAlert alert =
                getRequiredAlert(alertId);

        checkDataScope(alert, dataScope);

        LambdaQueryWrapper<AlertHandleRecord> recordWrapper =
                new LambdaQueryWrapper<>();

        recordWrapper.eq(
                AlertHandleRecord::getAlertId,
                alert.getId()
        );

        recordWrapper.orderByAsc(
                AlertHandleRecord::getHandleTime
        );

        recordWrapper.orderByAsc(
                AlertHandleRecord::getId
        );

        List<AlertHandleRecordVO> records =
                alertHandleRecordMapper
                        .selectList(recordWrapper)
                        .stream()
                        .map(this::toHandleRecordVO)
                        .toList();

        return toDetailVO(
                alert,
                records
        );
    }

    // =========================================================
    // 4. 确认告警
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessAlertHandleResultVO acknowledgeAlert(
            Long alertId,
            AlertAcknowledgeRequest request) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        MonitorDataScope dataScope =
                resolveDataScope(currentAdmin);

        normalizeAcknowledgeRequest(request);
        validateRequestId(request.getRequestId());

        BusinessAlert alert =
                getRequiredAlert(alertId);

        checkDataScope(alert, dataScope);

        String idempotentKey =
                ACK_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + alert.getId()
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                ACK_OPERATION,
                                "adminId",
                                currentAdmin.getId(),
                                "alertId",
                                alert.getId(),
                                "requestId",
                                request.getRequestId(),
                                "remark",
                                defaultString(
                                        request.getRemark()
                                )
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.MONITOR_ALERT_HANDLE.getCode(),
                alert.getId(),
                alert.getAlertNo(),
                requestHash,
                LocalDateTime.now().plusDays(1),
                currentAdmin.getId(),
                BusinessAlertHandleResultVO.class,
                () -> doAcknowledgeAlert(
                        alert,
                        currentAdmin,
                        request
                )
        );
    }

    private BusinessAlertHandleResultVO doAcknowledgeAlert(
            BusinessAlert alert,
            AdminUser currentAdmin,
            AlertAcknowledgeRequest request) {

        /*
         * 再次查询最新告警状态。
         *
         * 原因：
         * acknowledgeAlert 入口处查到的 alert 只是业务校验用；
         * 进入幂等 action 后，需要用最新状态进行状态机判断。
         */
        BusinessAlert currentAlert =
                getRequiredAlert(alert.getId());

        Integer beforeStatus =
                currentAlert.getAlertStatus();

        /*
         * 已确认：重复确认直接返回当前状态。
         * 这符合业务幂等：告警已经处于目标状态。
         */
        if (AlertStatusEnum.ACKNOWLEDGED.getCode()
                .equals(beforeStatus)) {

            return buildHandleResult(
                    currentAlert,
                    AlertHandleTypeEnum.ACKNOWLEDGE.getCode(),
                    "告警已确认，无需重复确认"
            );
        }

        /*
         * 已解决：无需确认。
         */
        if (AlertStatusEnum.RESOLVED.getCode()
                .equals(beforeStatus)) {

            return buildHandleResult(
                    currentAlert,
                    AlertHandleTypeEnum.ACKNOWLEDGE.getCode(),
                    "告警已解决，无需确认"
            );
        }

        if (!AlertStatusEnum.NEW.getCode()
                .equals(beforeStatus)) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_STATUS_NOT_ALLOWED,
                    "当前告警状态不允许确认"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        Integer currentVersion =
                currentAlert.getVersion() == null
                        ? 0
                        : currentAlert.getVersion();

        LambdaUpdateWrapper<BusinessAlert> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                BusinessAlert::getId,
                currentAlert.getId()
        );

        updateWrapper.eq(
                BusinessAlert::getVersion,
                currentVersion
        );

        updateWrapper.eq(
                BusinessAlert::getAlertStatus,
                AlertStatusEnum.NEW.getCode()
        );

        updateWrapper.set(
                BusinessAlert::getAlertStatus,
                AlertStatusEnum.ACKNOWLEDGED.getCode()
        );

        updateWrapper.set(
                BusinessAlert::getAcknowledgeUser,
                currentAdmin.getId()
        );

        updateWrapper.set(
                BusinessAlert::getAcknowledgeTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getUpdateTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getUpdateUser,
                currentAdmin.getId()
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                businessAlertMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_STATUS_NOT_ALLOWED,
                    "告警状态已发生变化，请刷新后重试"
            );
        }

        BusinessAlert updatedAlert =
                getRequiredAlert(currentAlert.getId());

        saveHandleRecord(
                updatedAlert,
                AlertHandleTypeEnum.ACKNOWLEDGE.getCode(),
                beforeStatus,
                AlertStatusEnum.ACKNOWLEDGED.getCode(),
                currentAdmin,
                request.getRemark(),
                request.getRequestId(),
                now
        );

        adminOperationLogService.recordSuccess(
                currentAdmin,
                MODULE_NAME,
                OPERATION_ACK,
                updatedAlert.getId(),
                updatedAlert.getAlertNo(),
                safeJson(
                        Map.of(
                                "alertId",
                                updatedAlert.getId(),
                                "requestId",
                                request.getRequestId(),
                                "remark",
                                defaultString(
                                        request.getRemark()
                                )
                        )
                ),
                safeJson(
                        Map.of(
                                "alertStatus",
                                updatedAlert.getAlertStatus(),
                                "version",
                                updatedAlert.getVersion()
                        )
                )
        );

        return buildHandleResult(
                updatedAlert,
                AlertHandleTypeEnum.ACKNOWLEDGE.getCode(),
                "告警确认成功"
        );
    }

    // =========================================================
    // 5. 解决告警
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessAlertHandleResultVO resolveAlert(
            Long alertId,
            AlertResolveRequest request) {

        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        MonitorDataScope dataScope =
                resolveDataScope(currentAdmin);

        normalizeResolveRequest(request);
        validateRequestId(request.getRequestId());

        BusinessAlert alert =
                getRequiredAlert(alertId);

        checkDataScope(alert, dataScope);

        String idempotentKey =
                RESOLVE_KEY_PREFIX
                        + currentAdmin.getId()
                        + ":"
                        + alert.getId()
                        + ":"
                        + request.getRequestId();

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                RESOLVE_OPERATION,
                                "adminId",
                                currentAdmin.getId(),
                                "alertId",
                                alert.getId(),
                                "requestId",
                                request.getRequestId(),
                                "resolveRemark",
                                request.getResolveRemark()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum.MONITOR_ALERT_HANDLE.getCode(),
                alert.getId(),
                alert.getAlertNo(),
                requestHash,
                LocalDateTime.now().plusDays(1),
                currentAdmin.getId(),
                BusinessAlertHandleResultVO.class,
                () -> doResolveAlert(
                        alert,
                        currentAdmin,
                        request
                )
        );
    }

    private BusinessAlertHandleResultVO doResolveAlert(
            BusinessAlert alert,
            AdminUser currentAdmin,
            AlertResolveRequest request) {

        BusinessAlert currentAlert =
                getRequiredAlert(alert.getId());

        Integer beforeStatus =
                currentAlert.getAlertStatus();

        if (AlertStatusEnum.RESOLVED.getCode()
                .equals(beforeStatus)) {

            return buildHandleResult(
                    currentAlert,
                    AlertHandleTypeEnum.RESOLVE.getCode(),
                    "告警已解决，无需重复解决"
            );
        }

        boolean canResolve =
                AlertStatusEnum.NEW.getCode()
                        .equals(beforeStatus)
                        || AlertStatusEnum.ACKNOWLEDGED.getCode()
                        .equals(beforeStatus);

        if (!canResolve) {
            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_STATUS_NOT_ALLOWED,
                    "当前告警状态不允许解决"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        Integer currentVersion =
                currentAlert.getVersion() == null
                        ? 0
                        : currentAlert.getVersion();

        LambdaUpdateWrapper<BusinessAlert> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                BusinessAlert::getId,
                currentAlert.getId()
        );

        updateWrapper.eq(
                BusinessAlert::getVersion,
                currentVersion
        );

        updateWrapper.in(
                BusinessAlert::getAlertStatus,
                AlertStatusEnum.NEW.getCode(),
                AlertStatusEnum.ACKNOWLEDGED.getCode()
        );

        updateWrapper.set(
                BusinessAlert::getAlertStatus,
                AlertStatusEnum.RESOLVED.getCode()
        );

        updateWrapper.set(
                BusinessAlert::getResolveUser,
                currentAdmin.getId()
        );

        updateWrapper.set(
                BusinessAlert::getResolveTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getResolveRemark,
                request.getResolveRemark()
        );

        updateWrapper.set(
                BusinessAlert::getUpdateTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getUpdateUser,
                currentAdmin.getId()
        );

        updateWrapper.setSql(
                "version = version + 1"
        );

        int updateRows =
                businessAlertMapper.update(
                        null,
                        updateWrapper
                );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_STATUS_NOT_ALLOWED,
                    "告警状态已发生变化，请刷新后重试"
            );
        }

        BusinessAlert updatedAlert =
                getRequiredAlert(currentAlert.getId());

        saveHandleRecord(
                updatedAlert,
                AlertHandleTypeEnum.RESOLVE.getCode(),
                beforeStatus,
                AlertStatusEnum.RESOLVED.getCode(),
                currentAdmin,
                request.getResolveRemark(),
                request.getRequestId(),
                now
        );

        adminOperationLogService.recordSuccess(
                currentAdmin,
                MODULE_NAME,
                OPERATION_RESOLVE,
                updatedAlert.getId(),
                updatedAlert.getAlertNo(),
                safeJson(
                        Map.of(
                                "alertId",
                                updatedAlert.getId(),
                                "requestId",
                                request.getRequestId(),
                                "resolveRemark",
                                request.getResolveRemark()
                        )
                ),
                safeJson(
                        Map.of(
                                "alertStatus",
                                updatedAlert.getAlertStatus(),
                                "version",
                                updatedAlert.getVersion()
                        )
                )
        );

        return buildHandleResult(
                updatedAlert,
                AlertHandleTypeEnum.RESOLVE.getCode(),
                "告警解决成功"
        );
    }

    // =========================================================
    // 统计查询
    // =========================================================

    private Long countAlerts(
            MonitorDataScope dataScope,
            Integer alertStatus,
            Integer alertLevel,
            Integer alertType,
            LocalDateTime beginTime,
            LocalDateTime endTime) {

        LambdaQueryWrapper<BusinessAlert> wrapper =
                new LambdaQueryWrapper<>();

        applyDataScope(wrapper, dataScope);

        if (alertStatus != null) {
            wrapper.eq(
                    BusinessAlert::getAlertStatus,
                    alertStatus
            );
        }

        if (alertLevel != null) {
            wrapper.eq(
                    BusinessAlert::getAlertLevel,
                    alertLevel
            );
        }

        if (alertType != null) {
            wrapper.eq(
                    BusinessAlert::getAlertType,
                    alertType
            );
        }

        if (beginTime != null) {
            wrapper.ge(
                    BusinessAlert::getCreateTime,
                    beginTime
            );
        }

        if (endTime != null) {
            wrapper.lt(
                    BusinessAlert::getCreateTime,
                    endTime
            );
        }

        return businessAlertMapper.selectCount(wrapper);
    }

    private Long countUnresolvedAlerts(
            MonitorDataScope dataScope) {

        LambdaQueryWrapper<BusinessAlert> wrapper =
                new LambdaQueryWrapper<>();

        applyDataScope(wrapper, dataScope);

        wrapper.in(
                BusinessAlert::getAlertStatus,
                AlertStatusEnum.NEW.getCode(),
                AlertStatusEnum.ACKNOWLEDGED.getCode()
        );

        return businessAlertMapper.selectCount(wrapper);
    }

    // =========================================================
    // 管理员与数据范围
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        StpKit.ADMIN.checkLogin();

        Object loginId =
                StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        Long adminId;

        try {
            adminId =
                    Long.valueOf(
                            loginId.toString()
                    );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录身份不合法"
            );
        }

        AdminUser admin =
                adminUserMapper.selectById(adminId);

        if (admin == null
                || isDeleted(admin.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                admin.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "管理员账号已被禁用"
            );
        }

        return admin;
    }

    private MonitorDataScope resolveDataScope(
            AdminUser admin) {

        if (SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            return new MonitorDataScope(
                    null,
                    null
            );
        }

        if (admin.getSchoolId() == null
                || admin.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }

        return new MonitorDataScope(
                admin.getSchoolId(),
                admin.getCampusId()
        );
    }

    private void applyDataScope(
            LambdaQueryWrapper<BusinessAlert> wrapper,
            MonitorDataScope dataScope) {

        if (dataScope.schoolId() != null) {
            wrapper.eq(
                    BusinessAlert::getSchoolId,
                    dataScope.schoolId()
            );
        }

        if (dataScope.campusId() != null) {
            wrapper.eq(
                    BusinessAlert::getCampusId,
                    dataScope.campusId()
            );
        }
    }

    private void checkDataScope(
            BusinessAlert alert,
            MonitorDataScope dataScope) {

        if (dataScope.schoolId() == null
                && dataScope.campusId() == null) {

            return;
        }

        boolean match =
                Objects.equals(
                        alert.getSchoolId(),
                        dataScope.schoolId()
                )
                        && Objects.equals(
                        alert.getCampusId(),
                        dataScope.campusId()
                );

        if (!match) {
            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_DATA_SCOPE_FORBIDDEN,
                    "无权访问该业务告警"
            );
        }
    }

    // =========================================================
    // 查询与校验
    // =========================================================

    private BusinessAlert getRequiredAlert(
            Long alertId) {

        if (alertId == null || alertId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警ID不合法"
            );
        }

        BusinessAlert alert =
                businessAlertMapper.selectById(alertId);

        if (alert == null
                || isDeleted(alert.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_ALERT_NOT_FOUND,
                    "业务告警不存在"
            );
        }

        return alert;
    }

    private void normalizePageQuery(
            BusinessAlertPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "查询参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {
            queryDTO.setPageNo(1L);
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {
            queryDTO.setPageSize(10L);
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(MAX_PAGE_SIZE);
        }

        queryDTO.setBizType(
                trimToNull(queryDTO.getBizType())
        );

        queryDTO.setBizNo(
                trimToNull(queryDTO.getBizNo())
        );

        queryDTO.setKeyword(
                trimToNull(queryDTO.getKeyword())
        );
    }

    private void validatePageQuery(
            BusinessAlertPageQueryDTO queryDTO) {

        if (queryDTO.getAlertStatus() != null
                && !AlertStatusEnum.isValid(
                queryDTO.getAlertStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_QUERY_PARAM_INVALID,
                    "告警状态不合法"
            );
        }

        if (queryDTO.getAlertLevel() != null
                && !AlertLevelEnum.isValid(
                queryDTO.getAlertLevel())) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_QUERY_PARAM_INVALID,
                    "告警级别不合法"
            );
        }

        if (queryDTO.getAlertType() != null
                && !AlertTypeEnum.isValid(
                queryDTO.getAlertType())) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_QUERY_PARAM_INVALID,
                    "告警类型不合法"
            );
        }

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.MONITOR_QUERY_PARAM_INVALID,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    private void normalizeAcknowledgeRequest(
            AlertAcknowledgeRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );
    }

    private void normalizeResolveRequest(
            AlertResolveRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setResolveRemark(
                trimToNull(request.getResolveRemark())
        );
    }

    private void validateRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (requestId.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度不能超过64位"
            );
        }
    }

    // =========================================================
    // 处理记录
    // =========================================================

    private void saveHandleRecord(
            BusinessAlert alert,
            Integer handleType,
            Integer beforeStatus,
            Integer afterStatus,
            AdminUser currentAdmin,
            String remark,
            String requestId,
            LocalDateTime handleTime) {

        AlertHandleRecord record =
                new AlertHandleRecord();

        record.setSchoolId(alert.getSchoolId());
        record.setCampusId(alert.getCampusId());

        record.setAlertId(alert.getId());
        record.setAlertNo(alert.getAlertNo());

        record.setHandleType(handleType);
        record.setBeforeStatus(beforeStatus);
        record.setAfterStatus(afterStatus);

        record.setHandleUser(currentAdmin.getId());
        record.setHandleUsername(currentAdmin.getUsername());
        record.setHandleRemark(remark);

        record.setRequestId(requestId);
        record.setRequestIp(getCurrentRequestIp());
        record.setTraceId(TraceIdContext.getTraceId());

        record.setHandleTime(handleTime);

        record.setCreateTime(handleTime);
        record.setUpdateTime(handleTime);
        record.setCreateUser(currentAdmin.getId());
        record.setUpdateUser(currentAdmin.getId());
        record.setDeleted(0L);

        int rows =
                alertHandleRecordMapper.insert(record);

        if (rows != 1 || record.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "告警处理记录保存失败"
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private BusinessAlertPageVO toPageVO(
            BusinessAlert alert) {

        return BusinessAlertPageVO.builder()
                .alertId(alert.getId())
                .alertNo(alert.getAlertNo())
                .alertKey(alert.getAlertKey())
                .alertTitle(alert.getAlertTitle())
                .alertContent(alert.getAlertContent())
                .alertType(alert.getAlertType())
                .alertTypeText(
                        AlertTypeEnum.getDesc(
                                alert.getAlertType()
                        )
                )
                .alertLevel(alert.getAlertLevel())
                .alertLevelText(
                        AlertLevelEnum.getDesc(
                                alert.getAlertLevel()
                        )
                )
                .alertStatus(alert.getAlertStatus())
                .alertStatusText(
                        AlertStatusEnum.getDesc(
                                alert.getAlertStatus()
                        )
                )
                .bizType(alert.getBizType())
                .bizId(alert.getBizId())
                .bizNo(alert.getBizNo())
                .sourceModule(alert.getSourceModule())
                .triggerRule(alert.getTriggerRule())
                .firstTriggerTime(alert.getFirstTriggerTime())
                .lastTriggerTime(alert.getLastTriggerTime())
                .triggerCount(alert.getTriggerCount())
                .acknowledgeTime(alert.getAcknowledgeTime())
                .resolveTime(alert.getResolveTime())
                .createTime(alert.getCreateTime())
                .build();
    }

    private BusinessAlertDetailVO toDetailVO(
            BusinessAlert alert,
            List<AlertHandleRecordVO> records) {

        return BusinessAlertDetailVO.builder()
                .alertId(alert.getId())
                .schoolId(alert.getSchoolId())
                .campusId(alert.getCampusId())
                .alertNo(alert.getAlertNo())
                .alertKey(alert.getAlertKey())
                .alertTitle(alert.getAlertTitle())
                .alertContent(alert.getAlertContent())
                .alertType(alert.getAlertType())
                .alertTypeText(
                        AlertTypeEnum.getDesc(
                                alert.getAlertType()
                        )
                )
                .alertLevel(alert.getAlertLevel())
                .alertLevelText(
                        AlertLevelEnum.getDesc(
                                alert.getAlertLevel()
                        )
                )
                .alertStatus(alert.getAlertStatus())
                .alertStatusText(
                        AlertStatusEnum.getDesc(
                                alert.getAlertStatus()
                        )
                )
                .bizType(alert.getBizType())
                .bizId(alert.getBizId())
                .bizNo(alert.getBizNo())
                .sourceSystem(alert.getSourceSystem())
                .sourceModule(alert.getSourceModule())
                .triggerRule(alert.getTriggerRule())
                .firstTriggerTime(alert.getFirstTriggerTime())
                .lastTriggerTime(alert.getLastTriggerTime())
                .triggerCount(alert.getTriggerCount())
                .acknowledgeUser(alert.getAcknowledgeUser())
                .acknowledgeTime(alert.getAcknowledgeTime())
                .resolveUser(alert.getResolveUser())
                .resolveTime(alert.getResolveTime())
                .resolveRemark(alert.getResolveRemark())
                .extraJson(alert.getExtraJson())
                .version(alert.getVersion())
                .createTime(alert.getCreateTime())
                .updateTime(alert.getUpdateTime())
                .handleRecords(records)
                .build();
    }

    private AlertHandleRecordVO toHandleRecordVO(
            AlertHandleRecord record) {

        return AlertHandleRecordVO.builder()
                .id(record.getId())
                .alertId(record.getAlertId())
                .alertNo(record.getAlertNo())
                .handleType(record.getHandleType())
                .handleTypeText(
                        AlertHandleTypeEnum.getDesc(
                                record.getHandleType()
                        )
                )
                .beforeStatus(record.getBeforeStatus())
                .beforeStatusText(
                        AlertStatusEnum.getDesc(
                                record.getBeforeStatus()
                        )
                )
                .afterStatus(record.getAfterStatus())
                .afterStatusText(
                        AlertStatusEnum.getDesc(
                                record.getAfterStatus()
                        )
                )
                .handleUser(record.getHandleUser())
                .handleUsername(record.getHandleUsername())
                .handleRemark(record.getHandleRemark())
                .requestId(record.getRequestId())
                .requestIp(record.getRequestIp())
                .traceId(record.getTraceId())
                .handleTime(record.getHandleTime())
                .build();
    }

    private BusinessAlertHandleResultVO buildHandleResult(
            BusinessAlert alert,
            Integer handleType,
            String message) {

        return BusinessAlertHandleResultVO.builder()
                .alertId(alert.getId())
                .alertNo(alert.getAlertNo())
                .alertStatus(alert.getAlertStatus())
                .alertStatusText(
                        AlertStatusEnum.getDesc(
                                alert.getAlertStatus()
                        )
                )
                .version(alert.getVersion())
                .handleType(handleType)
                .handleTypeText(
                        AlertHandleTypeEnum.getDesc(
                                handleType
                        )
                )
                .handleTime(LocalDateTime.now())
                .message(message)
                .build();
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private ZoneId resolveBusinessZone() {

        if (!StringUtils.hasText(businessTimeZone)) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "业务时区配置不能为空"
            );
        }

        try {
            return ZoneId.of(
                    businessTimeZone.trim()
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "业务时区配置不合法"
            );
        }
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private String getCurrentRequestIp() {

        HttpServletRequest request =
                getCurrentRequest();

        if (request == null) {
            return null;
        }

        return IpUtils.getClientIp(request);
    }

    private HttpServletRequest getCurrentRequest() {

        if (!(RequestContextHolder
                .getRequestAttributes()
                instanceof ServletRequestAttributes attributes)) {

            return null;
        }

        return attributes.getRequest();
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            Map<String, Object> sortedParams =
                    new TreeMap<>(requestParams);

            String json =
                    objectMapper.writeValueAsString(
                            sortedParams
                    );

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash =
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat.of().formatHex(hash);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    private String safeJson(Object object) {

        if (object == null) {
            return null;
        }

        try {
            return objectMapper.writeValueAsString(object);
        } catch (JsonProcessingException exception) {
            return String.valueOf(object);
        }
    }

    /**
     * 监控数据范围。
     *
     * schoolId/campusId 为空表示超级管理员查看全平台。
     */
    private record MonitorDataScope(
            Long schoolId,
            Long campusId) {
    }
}