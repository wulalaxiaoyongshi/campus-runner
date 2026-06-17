package com.campus.runner.modules.dashboard.service.impl;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.dashboard.mapper.AdminDashboardMapper;
import com.campus.runner.modules.dashboard.model.AdminDashboardStatisticsQuery;
import com.campus.runner.modules.dashboard.service.AdminDashboardService;
import com.campus.runner.modules.dashboard.vo.AdminDashboardOverviewVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * 管理端工作台统计服务实现。
 *
 * 本类独立完成：
 * 1. 管理员身份获取；
 * 2. 管理员状态校验；
 * 3. 学校、校区数据范围计算；
 * 4. 今日时间边界计算；
 * 5. 工作台统计查询；
 * 6. Redis 短期缓存；
 * 7. Redis 异常自动降级；
 * 8. 响应非空值规范化。
 *
 * 不调用订单、投诉、提现、钱包等模块的业务 Service。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminDashboardServiceImpl
        implements AdminDashboardService {

    /**
     * 管理员正常状态。
     */
    private static final Integer ADMIN_STATUS_ENABLED = 1;

    /**
     * 超级管理员标识。
     */
    private static final Integer SUPER_ADMIN_FLAG = 1;

    /**
     * 逻辑未删除值。
     */
    private static final Long NOT_DELETED = 0L;

    // =========================================================
    // 业务状态
    // =========================================================

    /**
     * 订单状态：待接单。
     */
    private static final Integer ORDER_STATUS_WAIT_ACCEPT = 1;

    /**
     * 订单状态：已完成。
     */
    private static final Integer ORDER_STATUS_COMPLETED = 6;

    /**
     * 投诉状态：处理中。
     */
    private static final Integer COMPLAINT_STATUS_PROCESSING = 1;

    /**
     * 跑腿员申请状态：待审核。
     */
    private static final Integer RUNNER_APPLICATION_STATUS_PENDING = 0;

    /**
     * 提现状态：待审核。
     */
    private static final Integer WITHDRAW_STATUS_PENDING = 0;

    /**
     * 平台收入状态：已入账。
     */
    private static final Integer PLATFORM_INCOME_STATUS_RECORDED = 1;

    /**
     * Redis 缓存前缀。
     */
    private static final String DASHBOARD_CACHE_PREFIX =
            "ADMIN:DASHBOARD:OVERVIEW:";

    private final AdminDashboardMapper adminDashboardMapper;

    private final AdminUserMapper adminUserMapper;

    private final StringRedisTemplate stringRedisTemplate;

    private final ObjectMapper objectMapper;

    /**
     * 业务时区。
     *
     * 默认使用 Asia/Shanghai，
     * 避免服务器部署到其他时区后“今日统计”发生偏移。
     */
    @Value("${campus-runner.business-time-zone:Asia/Shanghai}")
    private String businessTimeZone;

    /**
     * 工作台缓存时间。
     *
     * 默认缓存 30 秒。
     * 配置为 0 或负数时关闭缓存。
     */
    @Value("${campus-runner.dashboard.cache-ttl-seconds:30}")
    private long cacheTtlSeconds;

    /**
     * 查询工作台概览。
     */
    @Override
    public AdminDashboardOverviewVO getOverview() {

        /*
         * 1. 获取并校验当前管理员。
         */
        AdminUser currentAdmin =
                getCurrentEnabledAdmin();

        /*
         * 2. 根据管理员身份计算最终数据范围。
         */
        DashboardDataScope dataScope =
                resolveDataScope(currentAdmin);

        /*
         * 3. 使用明确的业务时区计算今日时间边界。
         */
        ZoneId zoneId = resolveBusinessZone();

        LocalDate statisticDate =
                LocalDate.now(zoneId);

        LocalDateTime todayStart =
                statisticDate.atStartOfDay();

        LocalDateTime tomorrowStart =
                statisticDate.plusDays(1)
                        .atStartOfDay();

        /*
         * 4. 构建缓存键。
         *
         * 缓存键包含：
         * 日期 + 学校 + 校区。
         *
         * 不同数据范围不会读取到彼此的统计结果。
         */
        String cacheKey =
                buildCacheKey(
                        statisticDate,
                        dataScope
                );

        /*
         * 5. 优先读取 Redis。
         *
         * Redis 不可用时不会导致接口失败，
         * 自动降级查询数据库。
         */
        AdminDashboardOverviewVO cachedResult =
                getCache(cacheKey);

        if (cachedResult != null) {
            return normalizeOverview(cachedResult);
        }

        /*
         * 6. 构建数据库统计条件。
         */
        AdminDashboardStatisticsQuery query =
                AdminDashboardStatisticsQuery.builder()
                        .schoolId(dataScope.schoolId())
                        .campusId(dataScope.campusId())
                        .todayStart(todayStart)
                        .tomorrowStart(tomorrowStart)
                        .waitingAcceptOrderStatus(
                                ORDER_STATUS_WAIT_ACCEPT
                        )
                        .completedOrderStatus(
                                ORDER_STATUS_COMPLETED
                        )
                        .processingComplaintStatus(
                                COMPLAINT_STATUS_PROCESSING
                        )
                        .pendingRunnerApplicationStatus(
                                RUNNER_APPLICATION_STATUS_PENDING
                        )
                        .pendingWithdrawStatus(
                                WITHDRAW_STATUS_PENDING
                        )
                        .recordedPlatformIncomeStatus(
                                PLATFORM_INCOME_STATUS_RECORDED
                        )
                        .build();

        /*
         * 7. 一次数据库请求返回所有统计值。
         */
        AdminDashboardOverviewVO overview =
                adminDashboardMapper.selectOverview(query);

        if (overview == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "工作台统计结果为空"
            );
        }

        /*
         * 8. 防止数据库驱动或自定义 SQL 返回 null。
         */
        overview = normalizeOverview(overview);

        /*
         * 9. 写入短期缓存。
         *
         * 缓存失败不会影响主业务返回。
         */
        setCache(cacheKey, overview);

        return overview;
    }

    // =========================================================
    // 管理员校验
    // =========================================================

    /**
     * 获取当前已登录、已启用管理员。
     */
    private AdminUser getCurrentEnabledAdmin() {

        StpKit.ADMIN.checkLogin();

        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员未登录或登录已失效"
            );
        }

        Long adminId;

        try {
            adminId = Long.valueOf(loginId.toString());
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

    /**
     * 计算当前管理员的数据范围。
     */
    private DashboardDataScope resolveDataScope(
            AdminUser admin) {

        /*
         * 超级管理员查看全平台统计。
         */
        if (SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            return new DashboardDataScope(
                    null,
                    null
            );
        }

        /*
         * 普通管理员必须绑定学校和校区。
         */
        if (admin.getSchoolId() == null
                || admin.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }

        return new DashboardDataScope(
                admin.getSchoolId(),
                admin.getCampusId()
        );
    }

    // =========================================================
    // 时间处理
    // =========================================================

    /**
     * 解析业务时区。
     *
     * 配置错误时直接阻止统计，
     * 避免悄悄使用错误时区产生错误财务数据。
     */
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

    // =========================================================
    // Redis 缓存
    // =========================================================

    /**
     * 构建工作台缓存键。
     */
    private String buildCacheKey(
            LocalDate statisticDate,
            DashboardDataScope dataScope) {

        String scopePart;

        if (dataScope.schoolId() == null
                && dataScope.campusId() == null) {

            scopePart = "GLOBAL";
        } else {
            scopePart =
                    "S"
                            + dataScope.schoolId()
                            + ":C"
                            + dataScope.campusId();
        }

        return DASHBOARD_CACHE_PREFIX
                + statisticDate
                + ":"
                + scopePart;
    }

    /**
     * 从 Redis 读取统计缓存。
     *
     * Redis 异常时返回 null，
     * 由调用方继续查询数据库。
     */
    private AdminDashboardOverviewVO getCache(
            String cacheKey) {

        if (cacheTtlSeconds <= 0) {
            return null;
        }

        try {
            String cacheValue =
                    stringRedisTemplate
                            .opsForValue()
                            .get(cacheKey);

            if (!StringUtils.hasText(cacheValue)) {
                return null;
            }

            return objectMapper.readValue(
                    cacheValue,
                    AdminDashboardOverviewVO.class
            );
        } catch (Exception exception) {

            log.warn(
                    "读取工作台统计缓存失败，已降级查询数据库，cacheKey={}",
                    cacheKey,
                    exception
            );

            return null;
        }
    }

    /**
     * 写入 Redis 统计缓存。
     *
     * 缓存失败不会中断工作台接口。
     */
    private void setCache(
            String cacheKey,
            AdminDashboardOverviewVO overview) {

        if (cacheTtlSeconds <= 0
                || overview == null) {

            return;
        }

        try {
            String cacheValue =
                    objectMapper.writeValueAsString(
                            overview
                    );

            stringRedisTemplate
                    .opsForValue()
                    .set(
                            cacheKey,
                            cacheValue,
                            Duration.ofSeconds(
                                    cacheTtlSeconds
                            )
                    );
        } catch (JsonProcessingException exception) {

            log.warn(
                    "工作台统计结果序列化失败，cacheKey={}",
                    cacheKey,
                    exception
            );

        } catch (Exception exception) {

            log.warn(
                    "写入工作台统计缓存失败，cacheKey={}",
                    cacheKey,
                    exception
            );
        }
    }

    // =========================================================
    // 返回值规范化
    // =========================================================

    /**
     * 保证所有统计字段非 null。
     */
    private AdminDashboardOverviewVO normalizeOverview(
            AdminDashboardOverviewVO overview) {

        if (overview.getTodayOrderCount() == null) {
            overview.setTodayOrderCount(0L);
        }

        if (overview.getTodayCompletedOrderCount() == null) {
            overview.setTodayCompletedOrderCount(0L);
        }

        if (overview.getWaitingAcceptOrderCount() == null) {
            overview.setWaitingAcceptOrderCount(0L);
        }

        if (overview.getProcessingComplaintCount() == null) {
            overview.setProcessingComplaintCount(0L);
        }

        if (overview.getPendingRunnerApplicationCount() == null) {
            overview.setPendingRunnerApplicationCount(0L);
        }

        if (overview.getPendingWithdrawCount() == null) {
            overview.setPendingWithdrawCount(0L);
        }

        if (overview.getTodayPlatformIncome() == null) {
            overview.setTodayPlatformIncome(
                    BigDecimal.ZERO.setScale(
                            2,
                            RoundingMode.HALF_UP
                    )
            );
        } else {
            overview.setTodayPlatformIncome(
                    overview.getTodayPlatformIncome()
                            .setScale(
                                    2,
                                    RoundingMode.HALF_UP
                            )
            );
        }

        return overview;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }

    /**
     * 工作台数据范围。
     */
    private record DashboardDataScope(
            Long schoolId,
            Long campusId) {
    }
}