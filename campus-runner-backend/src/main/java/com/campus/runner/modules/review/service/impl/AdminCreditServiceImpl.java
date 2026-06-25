package com.campus.runner.modules.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.review.dto.CreditAdjustmentRequest;
import com.campus.runner.modules.review.dto.CreditChangeCommand;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.dto.CreditRuleUpdateRequest;
import com.campus.runner.modules.review.entity.CreditAccount;
import com.campus.runner.modules.review.entity.CreditRecord;
import com.campus.runner.modules.review.entity.CreditRule;
import com.campus.runner.modules.review.enums.*;
import com.campus.runner.modules.review.mapper.CreditAccountMapper;
import com.campus.runner.modules.review.mapper.CreditRecordMapper;
import com.campus.runner.modules.review.mapper.CreditRuleMapper;
import com.campus.runner.modules.review.service.AdminCreditService;
import com.campus.runner.modules.review.service.CreditCoreService;
import com.campus.runner.modules.review.vo.CreditAdjustmentResultVO;
import com.campus.runner.modules.review.vo.CreditChangeResultVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;
import com.campus.runner.modules.review.vo.CreditRuleVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 后台信用管理服务实现。
 *
 * 企业级关键点：
 * 1. 管理端接口全部校验管理员登录状态。
 * 2. 普通管理员只能操作自己 school/campus 的数据。
 * 3. 修改信用规则使用 requestId 幂等 + version 乐观锁。
 * 4. 人工调整信用分使用 requestId 幂等。
 * 5. 人工调整信用分不直接 update credit_account，而是统一调用 CreditCoreService。
 * 6. 信用流水不可篡改，只能分页查询。
 */
@Service
@RequiredArgsConstructor
public class AdminCreditServiceImpl
        implements AdminCreditService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final String CREDIT_RULE_UPDATE_KEY_PREFIX =
            "ADMIN:CREDIT:RULE_UPDATE:";

    private static final String CREDIT_ADJUST_KEY_PREFIX =
            "ADMIN:CREDIT:ADJUST:";

    private static final String OP_CREDIT_RULE_UPDATE =
            "CREDIT_RULE_UPDATE";

    private static final String OP_CREDIT_ADJUST =
            "CREDIT_ADJUST";

    private final AdminUserMapper adminUserMapper;

    private final CreditRuleMapper creditRuleMapper;

    private final CreditAccountMapper creditAccountMapper;

    private final CreditRecordMapper creditRecordMapper;

    private final CreditCoreService creditCoreService;

    private final IdempotentService idempotentService;

    private final AdminOperationLogService adminOperationLogService;

    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 查询信用规则
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public List<CreditRuleVO> listCreditRules() {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        LambdaQueryWrapper<CreditRule> wrapper =
                new LambdaQueryWrapper<>();

        applyRuleDataScope(wrapper, adminUser);

        wrapper.orderByAsc(
                CreditRule::getScene
        );

        wrapper.orderByAsc(
                CreditRule::getRuleCode
        );

        wrapper.orderByAsc(
                CreditRule::getId
        );

        return creditRuleMapper
                .selectList(wrapper)
                .stream()
                .map(this::toCreditRuleVO)
                .toList();
    }

    // =========================================================
    // 2. 修改信用规则
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditRuleVO updateCreditRule(
            String ruleCode,
            CreditRuleUpdateRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        String normalizedRuleCode =
                trimToNull(ruleCode);

        if (!StringUtils.hasText(normalizedRuleCode)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用规则编码不能为空"
            );
        }

        normalizeCreditRuleUpdateRequest(request);
        validateCreditRuleUpdateRequest(request);

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put(
                "operationType",
                OP_CREDIT_RULE_UPDATE
        );
        hashParams.put(
                "operatorId",
                adminUser.getId()
        );
        hashParams.put(
                "ruleCode",
                normalizedRuleCode
        );
        hashParams.put(
                "requestId",
                request.getRequestId()
        );
        hashParams.put(
                "ruleName",
                request.getRuleName()
        );
        hashParams.put(
                "subjectRole",
                request.getSubjectRole()
        );
        hashParams.put(
                "minRating",
                request.getMinRating()
        );
        hashParams.put(
                "maxRating",
                request.getMaxRating()
        );
        hashParams.put(
                "changeScore",
                request.getChangeScore()
        );
        hashParams.put(
                "dailyLimit",
                request.getDailyLimit()
        );
        hashParams.put(
                "ruleStatus",
                request.getRuleStatus()
        );
        hashParams.put(
                "remark",
                request.getRemark()
        );

        String requestHash =
                buildRequestHash(hashParams);

        String idempotentKey =
                CREDIT_RULE_UPDATE_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + normalizedRuleCode
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CREDIT_RULE_UPDATE
                        .getCode(),
                null,
                normalizedRuleCode,
                requestHash,
                null,
                adminUser.getId(),
                CreditRuleVO.class,
                () -> doUpdateCreditRule(
                        normalizedRuleCode,
                        request,
                        adminUser
                )
        );
    }

    private CreditRuleVO doUpdateCreditRule(
            String ruleCode,
            CreditRuleUpdateRequest request,
            AdminUser adminUser) {

        CreditRule rule =
                creditRuleMapper
                        .selectByRuleCodeForUpdate(
                                ruleCode
                        );

        if (rule == null
                || isDeleted(rule.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_RULE_NOT_FOUND,
                    "信用规则不存在"
            );
        }

        checkRuleDataScope(rule, adminUser);

        validateRuleSceneConstraint(
                rule,
                request
        );

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<CreditRule> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CreditRule::getId,
                rule.getId()
        );

        wrapper.eq(
                CreditRule::getVersion,
                safeVersion(rule.getVersion())
        );

        wrapper.set(
                CreditRule::getRuleName,
                StringUtils.hasText(request.getRuleName())
                        ? request.getRuleName()
                        : rule.getRuleName()
        );

        wrapper.set(
                CreditRule::getSubjectRole,
                request.getSubjectRole()
        );

        wrapper.set(
                CreditRule::getMinRating,
                request.getMinRating()
        );

        wrapper.set(
                CreditRule::getMaxRating,
                request.getMaxRating()
        );

        wrapper.set(
                CreditRule::getChangeScore,
                request.getChangeScore()
        );

        wrapper.set(
                CreditRule::getDailyLimit,
                request.getDailyLimit()
        );

        wrapper.set(
                CreditRule::getRuleStatus,
                request.getRuleStatus()
        );

        wrapper.set(
                CreditRule::getRemark,
                request.getRemark()
        );

        wrapper.set(
                CreditRule::getUpdateTime,
                now
        );

        wrapper.set(
                CreditRule::getUpdateUser,
                adminUser.getId()
        );

        wrapper.setSql(
                "version = version + 1"
        );

        int rows =
                creditRuleMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_RULE_STATUS_NOT_ALLOWED,
                    "信用规则已发生变化，请刷新后重试"
            );
        }

        recordOperationLogSafely(
                adminUser,
                OP_CREDIT_RULE_UPDATE,
                rule.getId(),
                rule.getRuleCode(),
                "修改信用规则"
        );

        CreditRule updated =
                creditRuleMapper.selectById(
                        rule.getId()
                );

        return toCreditRuleVO(updated);
    }

    // =========================================================
    // 3. 分页查询信用流水
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<CreditRecordVO> pageCreditRecords(
            CreditRecordPageQueryDTO queryDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeCreditRecordPageQuery(queryDTO);

        LambdaQueryWrapper<CreditRecord> wrapper =
                new LambdaQueryWrapper<>();

        applyRecordDataScope(wrapper, adminUser);

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    CreditRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getSubjectRole() != null) {
            if (!ReviewRoleEnum.isValid(
                    queryDTO.getSubjectRole())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "主体角色不合法"
                );
            }

            wrapper.eq(
                    CreditRecord::getSubjectRole,
                    queryDTO.getSubjectRole()
            );
        }

        if (StringUtils.hasText(queryDTO.getRuleCode())) {
            wrapper.eq(
                    CreditRecord::getRuleCode,
                    queryDTO.getRuleCode()
            );
        }

        if (queryDTO.getChangeType() != null) {
            if (!CreditChangeTypeEnum.isValid(
                    queryDTO.getChangeType())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "信用变更类型不合法"
                );
            }

            wrapper.eq(
                    CreditRecord::getChangeType,
                    queryDTO.getChangeType()
            );
        }

        if (StringUtils.hasText(queryDTO.getBizType())) {
            wrapper.eq(
                    CreditRecord::getBizType,
                    queryDTO.getBizType()
            );
        }

        if (queryDTO.getBizId() != null) {
            wrapper.eq(
                    CreditRecord::getBizId,
                    queryDTO.getBizId()
            );
        }

        if (StringUtils.hasText(queryDTO.getBizNo())) {
            wrapper.like(
                    CreditRecord::getBizNo,
                    queryDTO.getBizNo()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    CreditRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    CreditRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                CreditRecord::getCreateTime
        );

        wrapper.orderByDesc(
                CreditRecord::getId
        );

        IPage<CreditRecord> page =
                creditRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<CreditRecordVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toCreditRecordVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 4. 管理员人工调整信用分
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditAdjustmentResultVO adjustCredit(
            CreditAdjustmentRequest request) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizeCreditAdjustmentRequest(request);
        validateCreditAdjustmentRequest(request);

        checkCreditAccountDataScopeIfExists(
                request.getUserId(),
                adminUser
        );

        Map<String, Object> hashParams =
                new TreeMap<>();

        hashParams.put(
                "operationType",
                OP_CREDIT_ADJUST
        );
        hashParams.put(
                "operatorId",
                adminUser.getId()
        );
        hashParams.put(
                "userId",
                request.getUserId()
        );
        hashParams.put(
                "subjectRole",
                request.getSubjectRole()
        );
        hashParams.put(
                "requestId",
                request.getRequestId()
        );
        hashParams.put(
                "changeScore",
                request.getChangeScore()
        );
        hashParams.put(
                "reason",
                request.getReason()
        );

        String requestHash =
                buildRequestHash(hashParams);

        String idempotentKey =
                CREDIT_ADJUST_KEY_PREFIX
                        + adminUser.getId()
                        + ":"
                        + request.getUserId()
                        + ":"
                        + request.getRequestId();

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CREDIT_ADJUSTMENT
                        .getCode(),
                request.getUserId(),
                String.valueOf(request.getUserId()),
                requestHash,
                null,
                adminUser.getId(),
                CreditAdjustmentResultVO.class,
                () -> doAdjustCredit(
                        request,
                        adminUser,
                        idempotentKey
                )
        );
    }

    private CreditAdjustmentResultVO doAdjustCredit(
            CreditAdjustmentRequest request,
            AdminUser adminUser,
            String idempotentKey) {

        CreditChangeCommand command =
                new CreditChangeCommand();

        command.setSchoolId(
                adminSchoolId(adminUser)
        );

        command.setCampusId(
                adminCampusId(adminUser)
        );

        command.setUserId(
                request.getUserId()
        );

        command.setSubjectRole(
                request.getSubjectRole()
        );

        command.setRuleCode(
                CreditRuleCodeConstant
                        .ADMIN_MANUAL_ADJUST
        );

        command.setChangeType(
                CreditChangeTypeEnum
                        .ADMIN_ADJUST
                        .getCode()
        );

        command.setChangeScore(
                request.getChangeScore()
        );

        command.setBizType(
                CreditBizTypeConstant
                        .ADMIN_ADJUST
        );

        command.setBizId(
                request.getUserId()
        );

        command.setBizNo(
                buildAdminAdjustBizNo(
                        adminUser,
                        request
                )
        );

        command.setIdempotentKey(
                idempotentKey
        );

        command.setRequestId(
                request.getRequestId()
        );

        command.setReason(
                request.getReason()
        );

        command.setOperatorType(
                CreditOperatorTypeEnum
                        .ADMIN
                        .getCode()
        );

        command.setOperatorId(
                adminUser.getId()
        );

        command.setExtra(
                Map.of(
                        "adminId",
                        adminUser.getId(),
                        "targetUserId",
                        request.getUserId(),
                        "subjectRole",
                        request.getSubjectRole(),
                        "changeScore",
                        request.getChangeScore(),
                        "reason",
                        request.getReason()
                )
        );

        command.setIncreaseManualAdjustCount(true);

        CreditChangeResultVO result =
                creditCoreService.applyCreditChange(
                        command
                );

        recordOperationLogSafely(
                adminUser,
                OP_CREDIT_ADJUST,
                request.getUserId(),
                String.valueOf(request.getUserId()),
                "人工调整信用分"
        );

        return CreditAdjustmentResultVO.builder()
                .userId(result.getUserId())
                .beforeScore(result.getBeforeScore())
                .changeScore(result.getChangeScore())
                .afterScore(result.getAfterScore())
                .beforeLevelCode(result.getBeforeLevelCode())
                .afterLevelCode(result.getAfterLevelCode())
                .recordNo(result.getRecordNo())
                .operationTime(result.getOperationTime())
                .message(
                        Boolean.TRUE.equals(result.getDuplicated())
                                ? "该调整已执行过，本次不重复调整"
                                : "信用分调整成功"
                )
                .build();
    }

    // =========================================================
    // 参数校验
    // =========================================================

    private void normalizeCreditRuleUpdateRequest(
            CreditRuleUpdateRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用规则修改请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setRuleName(
                trimToNull(request.getRuleName())
        );

        request.setRemark(
                trimToNull(request.getRemark())
        );
    }

    private void validateCreditRuleUpdateRequest(
            CreditRuleUpdateRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getSubjectRole() == null
                || !(Integer.valueOf(0).equals(request.getSubjectRole())
                || ReviewRoleEnum.isValid(request.getSubjectRole()))) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "作用对象角色不合法"
            );
        }

        if (request.getMinRating() != null
                && (request.getMinRating() < 1
                || request.getMinRating() > 5)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "最低评分必须在1到5之间"
            );
        }

        if (request.getMaxRating() != null
                && (request.getMaxRating() < 1
                || request.getMaxRating() > 5)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "最高评分必须在1到5之间"
            );
        }

        if (request.getMinRating() != null
                && request.getMaxRating() != null
                && request.getMinRating() > request.getMaxRating()) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "最低评分不能大于最高评分"
            );
        }

        if (request.getChangeScore() == null
                || request.getChangeScore() < -100
                || request.getChangeScore() > 100) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ADJUSTMENT_INVALID,
                    "信用分变化值必须在-100到100之间"
            );
        }

        if (request.getDailyLimit() != null
                && (request.getDailyLimit() < 0
                || request.getDailyLimit() > 999)) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "单日触发次数限制必须在0到999之间"
            );
        }

        if (!CreditRuleStatusEnum.isValid(
                request.getRuleStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用规则状态不合法"
            );
        }
    }

    private void validateRuleSceneConstraint(
            CreditRule rule,
            CreditRuleUpdateRequest request) {

        if (CreditSceneEnum.ORDER_REVIEW
                .getCode()
                .equals(rule.getScene())) {

            if (request.getMinRating() == null
                    || request.getMaxRating() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "订单评价规则必须配置评分范围"
                );
            }

            return;
        }

        /*
         * 非评价评分规则不需要评分范围。
         * 管理端传 null 即可。
         */
    }

    private void normalizeCreditRecordPageQuery(
            CreditRecordPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用流水分页参数不能为空"
            );
        }

        if (queryDTO.getPageNo() == null
                || queryDTO.getPageNo() < 1) {

            queryDTO.setPageNo(
                    (long) DEFAULT_PAGE_NO
            );
        }

        if (queryDTO.getPageSize() == null
                || queryDTO.getPageSize() < 1) {

            queryDTO.setPageSize(
                    (long) DEFAULT_PAGE_SIZE
            );
        }

        if (queryDTO.getPageSize() > MAX_PAGE_SIZE) {
            queryDTO.setPageSize(
                    (long) MAX_PAGE_SIZE
            );
        }

        queryDTO.setRuleCode(
                trimToNull(queryDTO.getRuleCode())
        );

        queryDTO.setBizType(
                trimToNull(queryDTO.getBizType())
        );

        queryDTO.setBizNo(
                trimToNull(queryDTO.getBizNo())
        );
    }

    private void normalizeCreditAdjustmentRequest(
            CreditAdjustmentRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "信用分调整请求不能为空"
            );
        }

        request.setRequestId(
                trimToNull(request.getRequestId())
        );

        request.setReason(
                trimToNull(request.getReason())
        );
    }

    private void validateCreditAdjustmentRequest(
            CreditAdjustmentRequest request) {

        validateRequestId(request.getRequestId());

        if (request.getUserId() == null
                || request.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "用户ID不合法"
            );
        }

        if (!ReviewRoleEnum.isValid(
                request.getSubjectRole())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "主体角色不合法"
            );
        }

        if (request.getChangeScore() == null
                || request.getChangeScore() == 0
                || request.getChangeScore() < -100
                || request.getChangeScore() > 100) {

            throw new BusinessException(
                    ErrorCodeEnum.CREDIT_ADJUSTMENT_INVALID,
                    "人工调整分数必须在-100到100之间，且不能为0"
            );
        }

        if (!StringUtils.hasText(
                request.getReason())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "调整原因不能为空"
            );
        }

        if (request.getReason().length() > 500) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "调整原因长度不能超过500位"
            );
        }
    }

    private void validateRequestId(String requestId) {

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
    // 数据权限
    // =========================================================

    private AdminUser getCurrentEnabledAdmin() {

        Object loginId;

        try {
            loginId =
                    StpKit.ADMIN.getLoginId();
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long adminId =
                Long.valueOf(loginId.toString());

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员账号已禁用"
            );
        }

        return adminUser;
    }

    private boolean isSuperAdmin(
            AdminUser adminUser) {

        return SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag()
        );
    }

    private Long adminSchoolId(
            AdminUser adminUser) {

        return adminUser.getSchoolId() == null
                ? DEFAULT_SCHOOL_ID
                : adminUser.getSchoolId();
    }

    private Long adminCampusId(
            AdminUser adminUser) {

        return adminUser.getCampusId() == null
                ? DEFAULT_CAMPUS_ID
                : adminUser.getCampusId();
    }

    private void applyRuleDataScope(
            LambdaQueryWrapper<CreditRule> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                CreditRule::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                CreditRule::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void applyRecordDataScope(
            LambdaQueryWrapper<CreditRecord> wrapper,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        wrapper.eq(
                CreditRecord::getSchoolId,
                adminSchoolId(adminUser)
        );

        wrapper.eq(
                CreditRecord::getCampusId,
                adminCampusId(adminUser)
        );
    }

    private void checkRuleDataScope(
            CreditRule rule,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(rule.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(rule.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该信用规则"
            );
        }
    }

    private void checkCreditAccountDataScopeIfExists(
            Long userId,
            AdminUser adminUser) {

        if (isSuperAdmin(adminUser)) {
            return;
        }

        CreditAccount account =
                creditAccountMapper.selectByUserId(
                        userId
                );

        if (account == null
                || isDeleted(account.getDeleted())) {
            return;
        }

        if (!adminSchoolId(adminUser)
                .equals(account.getSchoolId())
                || !adminCampusId(adminUser)
                .equals(account.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权调整该用户信用分"
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private CreditRuleVO toCreditRuleVO(
            CreditRule rule) {

        return CreditRuleVO.builder()
                .id(rule.getId())
                .schoolId(rule.getSchoolId())
                .campusId(rule.getCampusId())
                .ruleCode(rule.getRuleCode())
                .ruleName(rule.getRuleName())
                .scene(rule.getScene())
                .sceneText(
                        CreditSceneEnum.getDesc(
                                rule.getScene()
                        )
                )
                .subjectRole(rule.getSubjectRole())
                .subjectRoleText(
                        subjectRoleText(
                                rule.getSubjectRole()
                        )
                )
                .minRating(rule.getMinRating())
                .maxRating(rule.getMaxRating())
                .changeScore(rule.getChangeScore())
                .dailyLimit(rule.getDailyLimit())
                .ruleStatus(rule.getRuleStatus())
                .ruleStatusText(
                        CreditRuleStatusEnum.getDesc(
                                rule.getRuleStatus()
                        )
                )
                .remark(rule.getRemark())
                .version(rule.getVersion())
                .createTime(rule.getCreateTime())
                .updateTime(rule.getUpdateTime())
                .build();
    }

    private CreditRecordVO toCreditRecordVO(
            CreditRecord record) {

        return CreditRecordVO.builder()
                .id(record.getId())
                .recordNo(record.getRecordNo())
                .userId(record.getUserId())
                .userName(null)
                .subjectRole(record.getSubjectRole())
                .subjectRoleText(
                        subjectRoleText(
                                record.getSubjectRole()
                        )
                )
                .ruleCode(record.getRuleCode())
                .changeType(record.getChangeType())
                .changeTypeText(
                        CreditChangeTypeEnum.getDesc(
                                record.getChangeType()
                        )
                )
                .changeScore(record.getChangeScore())
                .beforeScore(record.getBeforeScore())
                .afterScore(record.getAfterScore())
                .bizType(record.getBizType())
                .bizId(record.getBizId())
                .bizNo(record.getBizNo())
                .reason(record.getReason())
                .operatorType(record.getOperatorType())
                .operatorTypeText(
                        CreditOperatorTypeEnum.getDesc(
                                record.getOperatorType()
                        )
                )
                .operatorId(record.getOperatorId())
                .operatorName(null)
                .createTime(record.getCreateTime())
                .build();
    }

    private String subjectRoleText(
            Integer subjectRole) {

        if (subjectRole == null) {
            return "";
        }

        if (subjectRole == 0) {
            return "不限";
        }

        return ReviewRoleEnum.getDesc(
                subjectRole
        );
    }

    // =========================================================
    // 工具方法
    // =========================================================

    private String buildRequestHash(
            Map<String, Object> params) {

        try {
            String json =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(params)
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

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

    private void recordOperationLogSafely(
            AdminUser adminUser,
            String operationType,
            Long bizId,
            String bizNo,
            String operationDesc) {

        try {
            adminOperationLogService.recordSuccess(
                    adminUser,
                    "REVIEW_CREDIT",
                    operationType,
                    bizId,
                    bizNo,
                    operationDesc,
                    null
            );
        } catch (Exception ignored) {
            /*
             * 操作日志失败不能影响主业务。
             */
        }
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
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
    /**
     * 构建人工调整信用分业务编号。
     *
     * 注意：
     * 1. credit_record.biz_no 数据库长度是 64。
     * 2. requestId 可能比较长，不能直接完整拼进去。
     * 3. 真正防重复靠 idempotentKey，不靠 bizNo。
     */
    private String buildAdminAdjustBizNo(
            AdminUser adminUser,
            CreditAdjustmentRequest request) {

        String requestId =
                request.getRequestId();

        String shortRequestId =
                requestId == null
                        ? "NONE"
                        : requestId.length() > 16
                        ? requestId.substring(0, 16)
                        : requestId;

        String bizNo =
                "ADJ:"
                        + request.getUserId()
                        + ":"
                        + adminUser.getId()
                        + ":"
                        + shortRequestId;

        if (bizNo.length() <= 64) {
            return bizNo;
        }

        return bizNo.substring(0, 64);
    }
}