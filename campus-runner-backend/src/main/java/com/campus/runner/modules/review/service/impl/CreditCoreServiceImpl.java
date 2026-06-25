package com.campus.runner.modules.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.review.dto.CreditChangeCommand;
import com.campus.runner.modules.review.entity.CreditAccount;
import com.campus.runner.modules.review.entity.CreditRecord;
import com.campus.runner.modules.review.entity.CreditRule;
import com.campus.runner.modules.review.enums.CreditAccountStatusEnum;
import com.campus.runner.modules.review.enums.CreditChangeTypeEnum;
import com.campus.runner.modules.review.enums.CreditLevelEnum;
import com.campus.runner.modules.review.enums.CreditOperatorTypeEnum;
import com.campus.runner.modules.review.enums.CreditRuleStatusEnum;
import com.campus.runner.modules.review.enums.ReviewRoleEnum;
import com.campus.runner.modules.review.mapper.CreditAccountMapper;
import com.campus.runner.modules.review.mapper.CreditRecordMapper;
import com.campus.runner.modules.review.mapper.CreditRuleMapper;
import com.campus.runner.modules.review.service.CreditCoreService;
import com.campus.runner.modules.review.support.ReviewCreditNoGenerator;
import com.campus.runner.modules.review.vo.CreditChangeResultVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;

/**
 * 信用账户核心服务实现。
 *
 * 企业级关键点：
 * 1. 信用账户自动初始化。
 * 2. 信用流水幂等，避免重复加分/扣分。
 * 3. 信用账户更新使用 version 乐观锁。
 * 4. 信用分变更必须先写流水，再更新账户。
 * 5. 信用分限制在 0 - 200 之间。
 * 6. 信用等级根据最终分数自动计算。
 */
@Service
@RequiredArgsConstructor
public class CreditCoreServiceImpl
        implements CreditCoreService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private static final Long NOT_DELETED = 0L;

    private static final Integer DEFAULT_CREDIT_SCORE = 100;

    private static final Integer MIN_CREDIT_SCORE = 0;

    private static final Integer MAX_CREDIT_SCORE = 200;

    private static final int MAX_REASON_LENGTH = 500;

    private static final int MAX_BIZ_TYPE_LENGTH = 64;

    private static final int MAX_BIZ_NO_LENGTH = 64;

    private static final int MAX_RULE_CODE_LENGTH = 64;

    private static final int MAX_IDEMPOTENT_KEY_LENGTH = 255;

    private static final int MAX_REQUEST_ID_LENGTH = 64;

    private final CreditRuleMapper creditRuleMapper;

    private final CreditAccountMapper creditAccountMapper;

    private final CreditRecordMapper creditRecordMapper;

    private final ReviewCreditNoGenerator reviewCreditNoGenerator;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 查询或创建信用账户
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditAccount getOrCreateAccount(
            Long userId,
            Long schoolId,
            Long campusId,
            Long operatorId) {

        validateUserId(userId);

        CreditAccount existing =
                creditAccountMapper.selectByUserId(userId);

        if (existing != null
                && !isDeleted(existing.getDeleted())) {

            return existing;
        }

        try {
            createAccount(
                    userId,
                    normalizeSchoolId(schoolId),
                    normalizeCampusId(campusId),
                    normalizeOperatorId(operatorId)
            );
        } catch (DuplicateKeyException ignored) {
            /*
             * 并发创建时，唯一键 uk_user_deleted 会兜底。
             * 被其他事务创建成功后，下面重新查询即可。
             */
        }

        CreditAccount created =
                creditAccountMapper.selectByUserId(userId);

        if (created == null
                || isDeleted(created.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ACCOUNT_NOT_FOUND,
                    "信用账户初始化失败"
            );
        }

        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public CreditAccount getAccount(Long userId) {

        validateUserId(userId);

        return creditAccountMapper.selectByUserId(
                userId
        );
    }

    // =========================================================
    // 信用规则
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public CreditRule resolveOrderReviewRule(
            Integer rating) {

        if (rating == null || rating < 1 || rating > 5) {
            throw new BusinessException(
                    ErrorCodeEnum.REVIEW_RATING_INVALID,
                    "评分必须在1到5之间"
            );
        }

        CreditRule rule =
                creditRuleMapper
                        .selectEnabledOrderReviewRuleByRating(
                                rating
                        );

        if (rule == null
                || isDeleted(rule.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_RULE_NOT_FOUND,
                    "未找到匹配的评价信用规则"
            );
        }

        if (!CreditRuleStatusEnum.ENABLED
                .getCode()
                .equals(rule.getRuleStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_RULE_STATUS_NOT_ALLOWED,
                    "信用规则未启用"
            );
        }

        return rule;
    }

    // =========================================================
    // 核心：应用信用分变更
    // =========================================================

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public CreditChangeResultVO applyCreditChange(
            CreditChangeCommand command) {

        normalizeCommand(command);
        validateCommand(command);

        /*
         * 1. 先用信用流水幂等键加锁查。
         *
         * 如果已存在流水，说明这次信用分变更已经执行过，
         * 不能重复修改 credit_account。
         */
        CreditRecord existingRecord =
                creditRecordMapper
                        .selectByIdempotentKeyForUpdate(
                                command.getIdempotentKey()
                        );

        if (existingRecord != null
                && !isDeleted(existingRecord.getDeleted())) {

            CreditAccount account =
                    creditAccountMapper.selectByUserId(
                            existingRecord.getUserId()
                    );

            return buildDuplicatedResult(
                    existingRecord,
                    account
            );
        }

        /*
         * 2. 查询或创建信用账户，并加锁。
         */
        CreditAccount account =
                getOrCreateAccountForUpdate(
                        command.getUserId(),
                        command.getSchoolId(),
                        command.getCampusId(),
                        command.getOperatorId()
                );

        if (!CreditAccountStatusEnum.NORMAL
                .getCode()
                .equals(account.getAccountStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ACCOUNT_STATUS_NOT_ALLOWED,
                    "信用账户已冻结，不能变更信用分"
            );
        }

        /*
         * 3. 计算分数和等级。
         */
        Integer beforeScore =
                safeScore(account.getCreditScore());

        Integer afterScore =
                clampScore(
                        beforeScore
                                + command.getChangeScore()
                );

        String beforeLevel =
                CreditLevelEnum.calculateLevel(
                        beforeScore
                );

        String afterLevel =
                CreditLevelEnum.calculateLevel(
                        afterScore
                );

        /*
         * 4. 先写信用流水。
         */
        CreditRecord record =
                createCreditRecord(
                        command,
                        beforeScore,
                        afterScore
                );

        /*
         * 5. 再更新信用账户汇总。
         */
        updateCreditAccount(
                account,
                afterScore,
                afterLevel,
                command
        );

        return CreditChangeResultVO.builder()
                .accountId(account.getId())
                .userId(command.getUserId())
                .subjectRole(command.getSubjectRole())
                .subjectRoleText(
                        ReviewRoleEnum.getDesc(
                                command.getSubjectRole()
                        )
                )
                .recordId(record.getId())
                .recordNo(record.getRecordNo())
                .ruleCode(record.getRuleCode())
                .changeType(record.getChangeType())
                .changeTypeText(
                        CreditChangeTypeEnum.getDesc(
                                record.getChangeType()
                        )
                )
                .beforeScore(beforeScore)
                .changeScore(command.getChangeScore())
                .afterScore(afterScore)
                .beforeLevelCode(beforeLevel)
                .beforeLevelText(
                        CreditLevelEnum.getDesc(beforeLevel)
                )
                .afterLevelCode(afterLevel)
                .afterLevelText(
                        CreditLevelEnum.getDesc(afterLevel)
                )
                .bizType(command.getBizType())
                .bizId(command.getBizId())
                .bizNo(command.getBizNo())
                .idempotentKey(command.getIdempotentKey())
                .duplicated(false)
                .operationTime(LocalDateTime.now())
                .message("信用分变更成功")
                .build();
    }

    // =========================================================
    // 账户创建与更新
    // =========================================================

    private CreditAccount getOrCreateAccountForUpdate(
            Long userId,
            Long schoolId,
            Long campusId,
            Long operatorId) {

        CreditAccount account =
                creditAccountMapper
                        .selectByUserIdForUpdate(userId);

        if (account != null
                && !isDeleted(account.getDeleted())) {

            return account;
        }

        try {
            createAccount(
                    userId,
                    schoolId,
                    campusId,
                    operatorId
            );
        } catch (DuplicateKeyException ignored) {
            /*
             * 并发初始化信用账户。
             * 重新 select for update 即可。
             */
        }

        CreditAccount created =
                creditAccountMapper
                        .selectByUserIdForUpdate(userId);

        if (created == null
                || isDeleted(created.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ACCOUNT_NOT_FOUND,
                    "信用账户初始化失败"
            );
        }

        return created;
    }

    private void createAccount(
            Long userId,
            Long schoolId,
            Long campusId,
            Long operatorId) {

        LocalDateTime now =
                LocalDateTime.now();

        CreditAccount account =
                new CreditAccount();

        account.setSchoolId(
                normalizeSchoolId(schoolId)
        );

        account.setCampusId(
                normalizeCampusId(campusId)
        );

        account.setUserId(userId);
        account.setCreditScore(DEFAULT_CREDIT_SCORE);

        account.setLevelCode(
                CreditLevelEnum.calculateLevel(
                        DEFAULT_CREDIT_SCORE
                )
        );

        account.setTotalReviewCount(0);
        account.setPositiveCount(0);
        account.setNegativeCount(0);
        account.setAppealCount(0);
        account.setAppealSuccessCount(0);
        account.setManualAdjustCount(0);

        account.setAccountStatus(
                CreditAccountStatusEnum.NORMAL.getCode()
        );

        account.setVersion(0);

        account.setCreateTime(now);
        account.setUpdateTime(now);
        account.setCreateUser(
                normalizeOperatorId(operatorId)
        );
        account.setUpdateUser(
                normalizeOperatorId(operatorId)
        );
        account.setDeleted(0L);

        int rows =
                creditAccountMapper.insert(account);

        if (rows != 1 || account.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "信用账户创建失败"
            );
        }
    }

    private void updateCreditAccount(
            CreditAccount account,
            Integer afterScore,
            String afterLevel,
            CreditChangeCommand command) {

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CreditAccount> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CreditAccount::getId,
                account.getId()
        );

        wrapper.eq(
                CreditAccount::getVersion,
                safeVersion(account.getVersion())
        );

        wrapper.eq(
                CreditAccount::getDeleted,
                NOT_DELETED
        );

        wrapper.set(
                CreditAccount::getCreditScore,
                afterScore
        );

        wrapper.set(
                CreditAccount::getLevelCode,
                afterLevel
        );

        wrapper.set(
                CreditAccount::getTotalReviewCount,
                safeInt(account.getTotalReviewCount())
                        + boolToInt(command.getIncreaseTotalReviewCount())
        );

        wrapper.set(
                CreditAccount::getPositiveCount,
                safeInt(account.getPositiveCount())
                        + boolToInt(command.getIncreasePositiveCount())
        );

        wrapper.set(
                CreditAccount::getNegativeCount,
                safeInt(account.getNegativeCount())
                        + boolToInt(command.getIncreaseNegativeCount())
        );

        wrapper.set(
                CreditAccount::getAppealCount,
                safeInt(account.getAppealCount())
                        + boolToInt(command.getIncreaseAppealCount())
        );

        wrapper.set(
                CreditAccount::getAppealSuccessCount,
                safeInt(account.getAppealSuccessCount())
                        + boolToInt(command.getIncreaseAppealSuccessCount())
        );

        wrapper.set(
                CreditAccount::getManualAdjustCount,
                safeInt(account.getManualAdjustCount())
                        + boolToInt(command.getIncreaseManualAdjustCount())
        );

        wrapper.set(
                CreditAccount::getUpdateTime,
                now
        );

        wrapper.set(
                CreditAccount::getUpdateUser,
                command.getOperatorId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                creditAccountMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_SCORE_CONCURRENT_CHANGED,
                    "信用账户分数已发生变化，请刷新后重试"
            );
        }
    }

    // =========================================================
    // 信用流水
    // =========================================================

    private CreditRecord createCreditRecord(
            CreditChangeCommand command,
            Integer beforeScore,
            Integer afterScore) {

        LocalDateTime now =
                LocalDateTime.now();

        CreditRecord record =
                new CreditRecord();

        record.setSchoolId(command.getSchoolId());
        record.setCampusId(command.getCampusId());

        record.setRecordNo(
                reviewCreditNoGenerator.creditRecordNo()
        );

        record.setUserId(command.getUserId());
        record.setSubjectRole(command.getSubjectRole());

        record.setRuleCode(command.getRuleCode());
        record.setChangeType(command.getChangeType());
        record.setChangeScore(command.getChangeScore());

        record.setBeforeScore(beforeScore);
        record.setAfterScore(afterScore);

        record.setBizType(command.getBizType());
        record.setBizId(command.getBizId());
        record.setBizNo(command.getBizNo());

        record.setIdempotentKey(
                command.getIdempotentKey()
        );

        record.setRequestId(
                command.getRequestId()
        );

        record.setReason(
                truncate(
                        command.getReason(),
                        MAX_REASON_LENGTH
                )
        );

        record.setOperatorType(
                command.getOperatorType()
        );

        record.setOperatorId(
                command.getOperatorId()
        );

        record.setExtraJson(
                serializeExtra(command.getExtra())
        );

        record.setCreateTime(now);
        record.setUpdateTime(now);
        record.setCreateUser(command.getOperatorId());
        record.setUpdateUser(command.getOperatorId());
        record.setDeleted(0L);

        try {
            int rows =
                    creditRecordMapper.insert(record);

            if (rows != 1 || record.getId() == null) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "信用流水创建失败"
                );
            }

            return record;

        } catch (DuplicateKeyException exception) {

            CreditRecord existing =
                    creditRecordMapper
                            .selectByIdempotentKeyForUpdate(
                                    command.getIdempotentKey()
                            );

            if (existing != null
                    && !isDeleted(existing.getDeleted())) {

                return existing;
            }

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_RECORD_DUPLICATED,
                    "信用流水重复创建失败"
            );
        }
    }

    private CreditChangeResultVO buildDuplicatedResult(
            CreditRecord record,
            CreditAccount account) {

        String beforeLevel =
                CreditLevelEnum.calculateLevel(
                        record.getBeforeScore()
                );

        String afterLevel =
                CreditLevelEnum.calculateLevel(
                        record.getAfterScore()
                );

        return CreditChangeResultVO.builder()
                .accountId(
                        account == null
                                ? null
                                : account.getId()
                )
                .userId(record.getUserId())
                .subjectRole(record.getSubjectRole())
                .subjectRoleText(
                        ReviewRoleEnum.getDesc(
                                record.getSubjectRole()
                        )
                )
                .recordId(record.getId())
                .recordNo(record.getRecordNo())
                .ruleCode(record.getRuleCode())
                .changeType(record.getChangeType())
                .changeTypeText(
                        CreditChangeTypeEnum.getDesc(
                                record.getChangeType()
                        )
                )
                .beforeScore(record.getBeforeScore())
                .changeScore(record.getChangeScore())
                .afterScore(record.getAfterScore())
                .beforeLevelCode(beforeLevel)
                .beforeLevelText(
                        CreditLevelEnum.getDesc(beforeLevel)
                )
                .afterLevelCode(afterLevel)
                .afterLevelText(
                        CreditLevelEnum.getDesc(afterLevel)
                )
                .bizType(record.getBizType())
                .bizId(record.getBizId())
                .bizNo(record.getBizNo())
                .idempotentKey(record.getIdempotentKey())
                .duplicated(true)
                .operationTime(record.getCreateTime())
                .message("信用流水已存在，本次重复请求不再变更信用分")
                .build();
    }

    // =========================================================
    // 参数标准化与校验
    // =========================================================

    private void normalizeCommand(
            CreditChangeCommand command) {

        if (command == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用分变更命令不能为空"
            );
        }

        command.setSchoolId(
                normalizeSchoolId(command.getSchoolId())
        );

        command.setCampusId(
                normalizeCampusId(command.getCampusId())
        );

        command.setRuleCode(
                trimToNull(command.getRuleCode())
        );

        command.setBizType(
                trimToNull(command.getBizType())
        );

        command.setBizNo(
                trimToNull(command.getBizNo())
        );

        command.setIdempotentKey(
                trimToNull(command.getIdempotentKey())
        );

        command.setRequestId(
                trimToNull(command.getRequestId())
        );

        command.setReason(
                trimToNull(command.getReason())
        );

        if (command.getChangeScore() == null) {
            command.setChangeScore(0);
        }

        if (command.getOperatorType() == null) {
            command.setOperatorType(
                    CreditOperatorTypeEnum.SYSTEM.getCode()
            );
        }

        if (command.getOperatorId() == null) {
            command.setOperatorId(
                    SYSTEM_OPERATOR_ID
            );
        }

        if (command.getIncreaseTotalReviewCount() == null) {
            command.setIncreaseTotalReviewCount(false);
        }

        if (command.getIncreasePositiveCount() == null) {
            command.setIncreasePositiveCount(false);
        }

        if (command.getIncreaseNegativeCount() == null) {
            command.setIncreaseNegativeCount(false);
        }

        if (command.getIncreaseAppealCount() == null) {
            command.setIncreaseAppealCount(false);
        }

        if (command.getIncreaseAppealSuccessCount() == null) {
            command.setIncreaseAppealSuccessCount(false);
        }

        if (command.getIncreaseManualAdjustCount() == null) {
            command.setIncreaseManualAdjustCount(false);
        }
    }

    private void validateCommand(
            CreditChangeCommand command) {

        validateUserId(command.getUserId());

        if (!ReviewRoleEnum.isValid(
                command.getSubjectRole())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用主体角色不合法"
            );
        }

        if (StringUtils.hasText(command.getRuleCode())
                && command.getRuleCode().length()
                > MAX_RULE_CODE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用规则编码长度不能超过64位"
            );
        }

        if (!CreditChangeTypeEnum.isValid(
                command.getChangeType())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ADJUSTMENT_INVALID,
                    "信用变更类型不合法"
            );
        }

        if (command.getChangeScore() < -100
                || command.getChangeScore() > 100) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ADJUSTMENT_INVALID,
                    "单次信用分变更必须在-100到100之间"
            );
        }

        if (!StringUtils.hasText(
                command.getBizType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水业务类型不能为空"
            );
        }

        if (command.getBizType().length()
                > MAX_BIZ_TYPE_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水业务类型长度不能超过64位"
            );
        }

        if (StringUtils.hasText(command.getBizNo())
                && command.getBizNo().length()
                > MAX_BIZ_NO_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水业务编号长度不能超过64位"
            );
        }

        if (!StringUtils.hasText(
                command.getIdempotentKey())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水幂等键不能为空"
            );
        }

        if (command.getIdempotentKey().length()
                > MAX_IDEMPOTENT_KEY_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水幂等键长度不能超过255位"
            );
        }

        if (StringUtils.hasText(command.getRequestId())
                && command.getRequestId().length()
                > MAX_REQUEST_ID_LENGTH) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度不能超过64位"
            );
        }

        if (!CreditOperatorTypeEnum.isValid(
                command.getOperatorType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水操作人类型不合法"
            );
        }

        if (command.getOperatorId() < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水操作人ID不合法"
            );
        }
    }

    private void validateUserId(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "用户ID不合法"
            );
        }
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private Long normalizeSchoolId(Long schoolId) {
        return schoolId == null || schoolId <= 0
                ? DEFAULT_SCHOOL_ID
                : schoolId;
    }

    private Long normalizeCampusId(Long campusId) {
        return campusId == null || campusId <= 0
                ? DEFAULT_CAMPUS_ID
                : campusId;
    }

    private Long normalizeOperatorId(Long operatorId) {
        return operatorId == null || operatorId < 0
                ? SYSTEM_OPERATOR_ID
                : operatorId;
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private Integer safeScore(Integer score) {
        return score == null
                ? DEFAULT_CREDIT_SCORE
                : score;
    }

    private Integer safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private Integer boolToInt(Boolean value) {
        return Boolean.TRUE.equals(value) ? 1 : 0;
    }

    private Integer clampScore(Integer score) {
        if (score == null) {
            return DEFAULT_CREDIT_SCORE;
        }

        if (score < MIN_CREDIT_SCORE) {
            return MIN_CREDIT_SCORE;
        }

        if (score > MAX_CREDIT_SCORE) {
            return MAX_CREDIT_SCORE;
        }

        return score;
    }

    private String serializeExtra(Object extra) {
        if (extra == null) {
            return null;
        }

        if (extra instanceof String stringExtra) {
            return stringExtra;
        }

        try {
            return objectMapper.writeValueAsString(extra);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "信用流水扩展信息序列化失败"
            );
        }
    }

    private String truncate(
            String value,
            int maxLength) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        if (value.length() <= maxLength) {
            return value;
        }

        return value.substring(0, maxLength);
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}