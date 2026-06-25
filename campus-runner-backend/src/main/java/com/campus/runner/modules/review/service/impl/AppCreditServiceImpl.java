package com.campus.runner.modules.review.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.entity.CreditAccount;
import com.campus.runner.modules.review.entity.CreditRecord;
import com.campus.runner.modules.review.enums.CreditAccountStatusEnum;
import com.campus.runner.modules.review.enums.CreditChangeTypeEnum;
import com.campus.runner.modules.review.enums.CreditLevelEnum;
import com.campus.runner.modules.review.enums.CreditOperatorTypeEnum;
import com.campus.runner.modules.review.enums.ReviewRoleEnum;
import com.campus.runner.modules.review.mapper.CreditRecordMapper;
import com.campus.runner.modules.review.service.AppCreditService;
import com.campus.runner.modules.review.service.CreditCoreService;
import com.campus.runner.modules.review.vo.CreditLevelRuleVO;
import com.campus.runner.modules.review.vo.CreditProfileVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * App 端信用档案服务实现。
 *
 * 设计重点：
 * 1. 用户只能查看自己的信用档案。
 * 2. 首次查询信用档案时，如果信用账户不存在，则自动初始化。
 * 3. App 查询信用流水时，强制 userId = 当前登录用户，防止越权。
 * 4. 信用档案只读展示，不允许 App 端直接修改信用分。
 */
@Service
@RequiredArgsConstructor
public class AppCreditServiceImpl
        implements AppCreditService {

    private static final Long DEFAULT_SCHOOL_ID = 1L;

    private static final Long DEFAULT_CAMPUS_ID = 1L;

    private static final int DEFAULT_PAGE_NO = 1;

    private static final int DEFAULT_PAGE_SIZE = 10;

    private static final int MAX_PAGE_SIZE = 100;

    private static final int RECENT_RECORD_LIMIT = 5;

    private final CreditCoreService creditCoreService;

    private final CreditRecordMapper creditRecordMapper;

    // =========================================================
    // 1. 查询我的信用档案
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditProfileVO getMyCreditProfile() {

        Long currentUserId =
                getCurrentAppUserId();

        /*
         * 首次访问信用档案时自动初始化信用账户。
         *
         * 注意：
         * 这里只创建 credit_account，不写 credit_record。
         * 因为“初始化账户”不属于信用分变化。
         */
        CreditAccount account =
                creditCoreService.getOrCreateAccount(
                        currentUserId,
                        DEFAULT_SCHOOL_ID,
                        DEFAULT_CAMPUS_ID,
                        currentUserId
                );

        List<CreditRecordVO> recentRecords =
                listRecentCreditRecords(
                        currentUserId
                );

        return toCreditProfileVO(
                account,
                recentRecords
        );
    }

    // =========================================================
    // 2. 分页查询我的信用流水
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<CreditRecordVO> pageMyCreditRecords(
            CreditRecordPageQueryDTO queryDTO) {

        Long currentUserId =
                getCurrentAppUserId();

        normalizePageQuery(queryDTO);

        LambdaQueryWrapper<CreditRecord> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 关键安全点：
         * App 端不允许传 userId 查别人。
         * 这里强制用当前登录用户 ID。
         */
        wrapper.eq(
                CreditRecord::getUserId,
                currentUserId
        );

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

        if (StringUtils.hasText(
                queryDTO.getRuleCode())) {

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

        if (StringUtils.hasText(
                queryDTO.getBizType())) {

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

        if (StringUtils.hasText(
                queryDTO.getBizNo())) {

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
    // 最近信用流水
    // =========================================================

    private List<CreditRecordVO> listRecentCreditRecords(
            Long userId) {

        LambdaQueryWrapper<CreditRecord> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CreditRecord::getUserId,
                userId
        );

        wrapper.orderByDesc(
                CreditRecord::getCreateTime
        );

        wrapper.orderByDesc(
                CreditRecord::getId
        );

        Page<CreditRecord> page =
                creditRecordMapper.selectPage(
                        new Page<>(
                                1,
                                RECENT_RECORD_LIMIT
                        ),
                        wrapper
                );

        return page.getRecords()
                .stream()
                .map(this::toCreditRecordVO)
                .toList();
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private CreditProfileVO toCreditProfileVO(
            CreditAccount account,
            List<CreditRecordVO> recentRecords) {

        String levelCode =
                StringUtils.hasText(account.getLevelCode())
                        ? account.getLevelCode()
                        : CreditLevelEnum.calculateLevel(
                        account.getCreditScore()
                );

        return CreditProfileVO.builder()
                .accountId(account.getId())
                .userId(account.getUserId())
                .creditScore(account.getCreditScore())
                .levelCode(levelCode)
                .levelText(
                        CreditLevelEnum.getDesc(levelCode)
                )
                .accountStatus(
                        account.getAccountStatus()
                )
                .accountStatusText(
                        CreditAccountStatusEnum.getDesc(
                                account.getAccountStatus()
                        )
                )
                .totalReviewCount(
                        safeInt(account.getTotalReviewCount())
                )
                .positiveCount(
                        safeInt(account.getPositiveCount())
                )
                .negativeCount(
                        safeInt(account.getNegativeCount())
                )
                .appealCount(
                        safeInt(account.getAppealCount())
                )
                .appealSuccessCount(
                        safeInt(account.getAppealSuccessCount())
                )
                .manualAdjustCount(
                        safeInt(account.getManualAdjustCount())
                )
                .createTime(account.getCreateTime())
                .updateTime(account.getUpdateTime())
                .recentRecords(recentRecords)
                .levelRules(buildCreditLevelRules())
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
                        ReviewRoleEnum.getDesc(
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

    private List<CreditLevelRuleVO> buildCreditLevelRules() {

        return List.of(
                CreditLevelRuleVO.builder()
                        .levelCode(CreditLevelEnum.S.getCode())
                        .levelText(CreditLevelEnum.S.getDesc())
                        .minScore(120)
                        .maxScore(200)
                        .description("信用优秀，优先展示和推荐")
                        .build(),

                CreditLevelRuleVO.builder()
                        .levelCode(CreditLevelEnum.A.getCode())
                        .levelText(CreditLevelEnum.A.getDesc())
                        .minScore(90)
                        .maxScore(119)
                        .description("信用良好，正常使用平台")
                        .build(),

                CreditLevelRuleVO.builder()
                        .levelCode(CreditLevelEnum.B.getCode())
                        .levelText(CreditLevelEnum.B.getDesc())
                        .minScore(70)
                        .maxScore(89)
                        .description("信用正常，建议保持良好履约")
                        .build(),

                CreditLevelRuleVO.builder()
                        .levelCode(CreditLevelEnum.C.getCode())
                        .levelText(CreditLevelEnum.C.getDesc())
                        .minScore(50)
                        .maxScore(69)
                        .description("信用较低，部分权益可能受影响")
                        .build(),

                CreditLevelRuleVO.builder()
                        .levelCode(CreditLevelEnum.D.getCode())
                        .levelText(CreditLevelEnum.D.getDesc())
                        .minScore(0)
                        .maxScore(49)
                        .description("信用较差，可能限制部分功能")
                        .build()
        );
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizePageQuery(
            CreditRecordPageQueryDTO queryDTO) {

        if (queryDTO == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "分页查询参数不能为空"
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

    private Long getCurrentAppUserId() {

        Object loginId;

        try {
            loginId =
                    StpKit.APP.getLoginId();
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

        try {
            return Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "登录用户ID不合法"
            );
        }
    }

    private Integer safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }
}