package com.campus.runner.modules.monitor.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.monitor.dto.BusinessAlertCreateCommand;
import com.campus.runner.modules.monitor.entity.BusinessAlert;
import com.campus.runner.modules.monitor.enums.AlertLevelEnum;
import com.campus.runner.modules.monitor.enums.AlertStatusEnum;
import com.campus.runner.modules.monitor.enums.AlertTypeEnum;
import com.campus.runner.modules.monitor.mapper.BusinessAlertMapper;
import com.campus.runner.modules.monitor.service.BusinessAlertCreateService;
import com.campus.runner.modules.monitor.support.MonitorAlertNoGenerator;
import com.campus.runner.modules.monitor.vo.BusinessAlertCreateResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 业务告警创建服务实现。
 *
 * 核心规则：
 * 1. 同一个 alertKey 只保留一条未删除告警。
 * 2. 如果告警未确认或已确认，再次触发时不新增，只合并。
 * 3. 合并逻辑：trigger_count + 1，last_trigger_time 更新。
 * 4. 如果告警已解决：
 *    - reopenResolved = true，则重新打开为未确认；
 *    - reopenResolved = false，则只更新触发次数，不改变状态。
 * 5. 告警编号使用雪花算法生成。
 */
@Service
@RequiredArgsConstructor
public class BusinessAlertCreateServiceImpl
        implements BusinessAlertCreateService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Long NOT_DELETED = 0L;

    private static final String DEFAULT_SOURCE_SYSTEM =
            "campus-runner-backend";

    private static final int MAX_TITLE_LENGTH = 128;

    private static final int MAX_CONTENT_LENGTH = 1000;

    private static final int MAX_ALERT_KEY_LENGTH = 128;

    private static final int MAX_BIZ_TYPE_LENGTH = 64;

    private static final int MAX_BIZ_NO_LENGTH = 64;

    private static final int MAX_SOURCE_MODULE_LENGTH = 64;

    private static final int MAX_TRIGGER_RULE_LENGTH = 255;

    private final BusinessAlertMapper businessAlertMapper;

    private final MonitorAlertNoGenerator monitorAlertNoGenerator;

    /**
     * 创建或合并告警。
     *
     * 为什么加事务：
     * 1. selectByAlertKeyForUpdate 需要在事务中生效；
     * 2. 查询和更新必须是一个原子过程；
     * 3. 防止并发重复创建或覆盖 trigger_count。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public BusinessAlertCreateResultVO createOrMergeAlert(
            BusinessAlertCreateCommand command) {

        normalizeCommand(command);
        validateCommand(command);

        /*
         * 1. 根据 alertKey 当前读并加锁。
         *
         * 如果已经有同 key 告警，则当前事务会锁住这条记录。
         */
        BusinessAlert existing =
                businessAlertMapper
                        .selectByAlertKeyForUpdate(
                                command.getAlertKey()
                        );

        if (existing != null
            && !isDeleted(existing.getDeleted())) {

            return mergeExistingAlert(
                    existing,
                    command
            );
        }

        /*
         * 2. 没有同 key 告警，创建新告警。
         *
         * 即使这里查询不到，并发情况下也可能两个线程同时插入。
         * 所以数据库唯一索引 uk_alert_key_deleted 是最终兜底。
         */
        try {
            return createNewAlert(command);
        } catch (DuplicateKeyException exception) {

            /*
             * 3. 并发兜底：
             *
             * 如果两个线程同时创建同一个 alertKey：
             * A 插入成功；
             * B 插入时唯一键冲突；
             *
             * B 不应该直接报错，而是重新读取已有记录并合并。
             */
            BusinessAlert concurrentExisting =
                    businessAlertMapper
                            .selectByAlertKeyForUpdate(
                                    command.getAlertKey()
                            );

            if (concurrentExisting == null
                || isDeleted(
                    concurrentExisting.getDeleted())) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "告警并发创建失败"
                );
            }

            return mergeExistingAlert(
                    concurrentExisting,
                    command
            );
        }
    }

    // =========================================================
    // 新建告警
    // =========================================================

    private BusinessAlertCreateResultVO createNewAlert(
            BusinessAlertCreateCommand command) {

        LocalDateTime now =
                LocalDateTime.now();

        Long operatorId =
                command.getOperatorId();

        BusinessAlert alert =
                new BusinessAlert();

        alert.setSchoolId(command.getSchoolId());
        alert.setCampusId(command.getCampusId());

        alert.setAlertNo(
                monitorAlertNoGenerator.nextAlertNo()
        );

        alert.setAlertKey(command.getAlertKey());

        alert.setAlertTitle(command.getAlertTitle());
        alert.setAlertContent(command.getAlertContent());

        alert.setAlertType(command.getAlertType());
        alert.setAlertLevel(command.getAlertLevel());
        alert.setAlertStatus(
                AlertStatusEnum.NEW.getCode()
        );

        alert.setBizType(command.getBizType());
        alert.setBizId(command.getBizId());
        alert.setBizNo(command.getBizNo());

        alert.setSourceSystem(command.getSourceSystem());
        alert.setSourceModule(command.getSourceModule());
        alert.setTriggerRule(command.getTriggerRule());

        alert.setFirstTriggerTime(now);
        alert.setLastTriggerTime(now);
        alert.setTriggerCount(1);

        alert.setExtraJson(command.getExtraJson());

        alert.setVersion(0);

        alert.setCreateTime(now);
        alert.setUpdateTime(now);
        alert.setCreateUser(operatorId);
        alert.setUpdateUser(operatorId);
        alert.setDeleted(0L);

        int rows =
                businessAlertMapper.insert(alert);

        if (rows != 1
            || alert.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "业务告警创建失败"
            );
        }

        return toCreateResult(
                alert,
                true,
                false,
                false
        );
    }

    // =========================================================
    // 合并已有告警
    // =========================================================

    private BusinessAlertCreateResultVO mergeExistingAlert(
            BusinessAlert existing,
            BusinessAlertCreateCommand command) {

        Integer beforeStatus =
                existing.getAlertStatus();

        boolean resolved =
                AlertStatusEnum.RESOLVED.getCode()
                        .equals(beforeStatus);

        boolean ignored =
                AlertStatusEnum.IGNORED.getCode()
                        .equals(beforeStatus);

        boolean reopen =
                Boolean.TRUE.equals(
                        command.getReopenResolved()
                )
                && (resolved || ignored);

        LocalDateTime now =
                LocalDateTime.now();

        Integer oldVersion =
                existing.getVersion() == null
                        ? 0
                        : existing.getVersion();

        LambdaUpdateWrapper<BusinessAlert> updateWrapper =
                new LambdaUpdateWrapper<>();

        updateWrapper.eq(
                BusinessAlert::getId,
                existing.getId()
        );

        updateWrapper.eq(
                BusinessAlert::getVersion,
                oldVersion
        );

        /*
         * 更新基础信息。
         *
         * 再次触发时，标题、内容、等级、规则说明可能有更新。
         */
        updateWrapper.set(
                BusinessAlert::getAlertTitle,
                command.getAlertTitle()
        );

        updateWrapper.set(
                BusinessAlert::getAlertContent,
                command.getAlertContent()
        );

        /*
         * 告警级别只升不降。
         *
         * 例如：
         * 第一次是一般告警，第二次变成严重告警，可以升级；
         * 第一次是严重告警，第二次是一般告警，不降级。
         */
        Integer newLevel =
                maxLevel(
                        existing.getAlertLevel(),
                        command.getAlertLevel()
                );

        updateWrapper.set(
                BusinessAlert::getAlertLevel,
                newLevel
        );

        updateWrapper.set(
                BusinessAlert::getSourceSystem,
                command.getSourceSystem()
        );

        updateWrapper.set(
                BusinessAlert::getSourceModule,
                command.getSourceModule()
        );

        updateWrapper.set(
                BusinessAlert::getTriggerRule,
                command.getTriggerRule()
        );

        updateWrapper.set(
                BusinessAlert::getExtraJson,
                command.getExtraJson()
        );

        updateWrapper.set(
                BusinessAlert::getLastTriggerTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getUpdateTime,
                now
        );

        updateWrapper.set(
                BusinessAlert::getUpdateUser,
                command.getOperatorId()
        );

        /*
         * 如果允许重新打开已解决或已忽略告警，
         * 则把状态重新置为未确认。
         */
        if (reopen) {
            updateWrapper.set(
                    BusinessAlert::getAlertStatus,
                    AlertStatusEnum.NEW.getCode()
            );

            updateWrapper.set(
                    BusinessAlert::getAcknowledgeUser,
                    null
            );

            updateWrapper.set(
                    BusinessAlert::getAcknowledgeTime,
                    null
            );

            updateWrapper.set(
                    BusinessAlert::getResolveUser,
                    null
            );

            updateWrapper.set(
                    BusinessAlert::getResolveTime,
                    null
            );

            updateWrapper.set(
                    BusinessAlert::getResolveRemark,
                    null
            );
        }

        updateWrapper.setSql(
                "trigger_count = trigger_count + 1, version = version + 1"
        );

        int rows =
                businessAlertMapper.update(
                        null,
                        updateWrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "业务告警合并失败，请重试"
            );
        }

        BusinessAlert updated =
                businessAlertMapper.selectById(
                        existing.getId()
                );

        if (updated == null
            || isDeleted(updated.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "业务告警合并后查询失败"
            );
        }

        return toCreateResult(
                updated,
                false,
                true,
                reopen
        );
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeCommand(
            BusinessAlertCreateCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警创建命令不能为空"
            );
        }

        if (command.getSchoolId() == null) {
            command.setSchoolId(
                    DEFAULT_SCHOOL_ID
            );
        }

        if (command.getCampusId() == null) {
            command.setCampusId(
                    DEFAULT_CAMPUS_ID
            );
        }

        command.setAlertKey(
                trimToNull(command.getAlertKey())
        );

        command.setAlertTitle(
                trimToNull(command.getAlertTitle())
        );

        command.setAlertContent(
                trimToNull(command.getAlertContent())
        );

        command.setBizType(
                trimToNull(command.getBizType())
        );

        command.setBizNo(
                trimToNull(command.getBizNo())
        );

        command.setSourceSystem(
                trimToNull(command.getSourceSystem())
        );

        command.setSourceModule(
                trimToNull(command.getSourceModule())
        );

        command.setTriggerRule(
                trimToNull(command.getTriggerRule())
        );

        command.setExtraJson(
                trimToNull(command.getExtraJson())
        );

        if (!StringUtils.hasText(
                command.getSourceSystem())) {

            command.setSourceSystem(
                    DEFAULT_SOURCE_SYSTEM
            );
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(
                    SYSTEM_OPERATOR_ID
            );
        }

        if (command.getReopenResolved() == null) {
            command.setReopenResolved(false);
        }
    }

    private void validateCommand(
            BusinessAlertCreateCommand command) {

        if (command.getSchoolId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警学校ID不合法"
            );
        }

        if (command.getCampusId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警校区ID不合法"
            );
        }

        if (!StringUtils.hasText(
                command.getAlertKey())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警去重键不能为空"
            );
        }

        if (command.getAlertKey().length()
            > MAX_ALERT_KEY_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警去重键长度不能超过128位"
            );
        }

        if (!StringUtils.hasText(
                command.getAlertTitle())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警标题不能为空"
            );
        }

        if (command.getAlertTitle().length()
            > MAX_TITLE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警标题长度不能超过128位"
            );
        }

        if (!StringUtils.hasText(
                command.getAlertContent())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警内容不能为空"
            );
        }

        if (command.getAlertContent().length()
            > MAX_CONTENT_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警内容长度不能超过1000位"
            );
        }

        if (!AlertTypeEnum.isValid(
                command.getAlertType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警类型不合法"
            );
        }

        if (!AlertLevelEnum.isValid(
                command.getAlertLevel())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "告警级别不合法"
            );
        }

        if (StringUtils.hasText(
                command.getBizType())
            && command.getBizType().length()
               > MAX_BIZ_TYPE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "业务类型长度不能超过64位"
            );
        }

        if (StringUtils.hasText(
                command.getBizNo())
            && command.getBizNo().length()
               > MAX_BIZ_NO_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "业务编号长度不能超过64位"
            );
        }

        if (StringUtils.hasText(
                command.getSourceModule())
            && command.getSourceModule().length()
               > MAX_SOURCE_MODULE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "来源模块长度不能超过64位"
            );
        }

        if (StringUtils.hasText(
                command.getTriggerRule())
            && command.getTriggerRule().length()
               > MAX_TRIGGER_RULE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "触发规则长度不能超过255位"
            );
        }

        if (command.getOperatorId() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "操作人ID不合法"
            );
        }
    }

    // =========================================================
    // 转换与工具方法
    // =========================================================

    private BusinessAlertCreateResultVO toCreateResult(
            BusinessAlert alert,
            boolean created,
            boolean merged,
            boolean reopened) {

        return BusinessAlertCreateResultVO.builder()
                .alertId(alert.getId())
                .alertNo(alert.getAlertNo())
                .alertKey(alert.getAlertKey())
                .alertStatus(alert.getAlertStatus())
                .alertStatusText(
                        AlertStatusEnum.getDesc(
                                alert.getAlertStatus()
                        )
                )
                .created(created)
                .merged(merged)
                .reopened(reopened)
                .triggerCount(alert.getTriggerCount())
                .firstTriggerTime(alert.getFirstTriggerTime())
                .lastTriggerTime(alert.getLastTriggerTime())
                .build();
    }

    private Integer maxLevel(
            Integer oldLevel,
            Integer newLevel) {

        if (oldLevel == null) {
            return newLevel;
        }

        if (newLevel == null) {
            return oldLevel;
        }

        return Math.max(
                oldLevel,
                newLevel
        );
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
}