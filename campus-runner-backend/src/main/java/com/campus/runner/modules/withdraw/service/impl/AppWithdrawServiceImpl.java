package com.campus.runner.modules.withdraw.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.RunnerStatusEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.entity.WalletFlow;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import com.campus.runner.modules.wallet.mapper.WalletFlowMapper;
import com.campus.runner.modules.withdraw.dto.AppWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApplyDTO;
import com.campus.runner.modules.withdraw.entity.WithdrawRecord;
import com.campus.runner.modules.withdraw.enums.WithdrawAccountTypeEnum;
import com.campus.runner.modules.withdraw.enums.WithdrawStatusEnum;
import com.campus.runner.modules.withdraw.mapper.WithdrawRecordMapper;
import com.campus.runner.modules.withdraw.service.AppWithdrawService;
import com.campus.runner.modules.withdraw.support.WithdrawAccountCipher;
import com.campus.runner.modules.withdraw.support.WithdrawNoGenerator;
import com.campus.runner.modules.withdraw.vo.AppWithdrawVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 小程序提现服务实现。
 *
 * 本类独立负责：
 * 1. App 用户身份校验；
 * 2. 跑腿员认证状态校验；
 * 3. 提现参数校验；
 * 4. 提现幂等；
 * 5. 冻结钱包余额；
 * 6. 创建提现记录；
 * 7. 创建钱包流水；
 * 8. 提现记录分页；
 * 9. 收款账号脱敏和加密。
 *
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
public class AppWithdrawServiceImpl
        implements AppWithdrawService {

    private static final Long NOT_DELETED = 0L;

    /**
     * 钱包账户正常状态。
     */
    private static final Integer WALLET_STATUS_NORMAL = 1;

    /**
     * 跑腿员档案正常状态。
     */
    private static final Integer RUNNER_PROFILE_NORMAL = 1;

    /**
     * 钱包流水类型：提现冻结。
     */
    private static final Integer FLOW_TYPE_WITHDRAW_FREEZE = 2;

    /**
     * 资金方向：冻结。
     */
    private static final Integer FLOW_DIRECTION_FREEZE = 3;

    /**
     * 流水成功。
     */
    private static final Integer FLOW_STATUS_SUCCESS = 1;

    private static final String APPLY_KEY_PREFIX =
            "APP_WITHDRAW:APPLY:";

    private static final String APPLY_OPERATION =
            "APP_WITHDRAW_APPLY";

    private final WithdrawRecordMapper withdrawRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletFlowMapper walletFlowMapper;
    private final SysUserMapper sysUserMapper;
    private final RunnerProfileMapper runnerProfileMapper;
    private final IdempotentService idempotentService;
    private final WithdrawAccountCipher accountCipher;
    private final ObjectMapper objectMapper;

    @Value("${campus-runner.withdraw.min-amount:1.00}")
    private BigDecimal minWithdrawAmount;

    @Value("${campus-runner.withdraw.max-amount:10000.00}")
    private BigDecimal maxWithdrawAmount;

    @Value("${campus-runner.withdraw.fee:0.00}")
    private BigDecimal withdrawFee;

    // =========================================================
    // 1. 我的提现记录
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<AppWithdrawVO> pageMyWithdraws(
            AppWithdrawPageQueryDTO queryDTO) {

        Long userId = getCurrentAppUserId();

        getEnabledAppUser(userId);

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<WithdrawRecord> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * userId 必须来自登录态。
         */
        wrapper.eq(
                WithdrawRecord::getUserId,
                userId
        );

        if (queryDTO.getWithdrawStatus() != null) {
            wrapper.eq(
                    WithdrawRecord::getWithdrawStatus,
                    queryDTO.getWithdrawStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    WithdrawRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    WithdrawRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                WithdrawRecord::getCreateTime
        );

        wrapper.orderByDesc(
                WithdrawRecord::getId
        );

        Page<WithdrawRecord> page =
                withdrawRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AppWithdrawVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAppWithdrawVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 提交提现申请
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppWithdrawVO applyWithdraw(
            WithdrawApplyDTO applyDTO) {

        Long userId = getCurrentAppUserId();

        SysUser user =
                getEnabledAppUser(userId);

        /*
         * 只有已认证跑腿员可以提现。
         */
        checkCertifiedRunner(user);

        normalizeApplyDTO(applyDTO);
        validateApplyDTO(applyDTO);

        WalletAccount wallet =
                getRequiredWallet(userId);

        String idempotentKey =
                APPLY_KEY_PREFIX
                        + userId
                        + ":"
                        + applyDTO.getRequestId();

        Map<String, Object> params =
                new TreeMap<>();

        params.put("operationType", APPLY_OPERATION);
        params.put("userId", userId);
        params.put(
                "withdrawAmount",
                normalizeMoney(
                        applyDTO.getWithdrawAmount()
                )
        );
        params.put(
                "withdrawAccountType",
                applyDTO.getWithdrawAccountType()
        );
        params.put(
                "accountName",
                applyDTO.getAccountName()
        );
        params.put(
                "accountNo",
                applyDTO.getAccountNo()
        );

        String requestHash =
                buildRequestHash(params);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .WITHDRAW_APPLY
                        .getCode(),
                null,
                null,
                requestHash,
                null,
                userId,
                AppWithdrawVO.class,
                () -> doApplyWithdraw(
                        user,
                        wallet,
                        userId,
                        applyDTO
                )
        );
    }

    /**
     * 真正执行提现申请。
     */
    private AppWithdrawVO doApplyWithdraw(
            SysUser user,
            WalletAccount wallet,
            Long userId,
            WithdrawApplyDTO applyDTO) {

        BigDecimal amount =
                normalizeMoney(
                        applyDTO.getWithdrawAmount()
                );

        BigDecimal fee =
                normalizeMoney(withdrawFee);

        if (fee == null) {
            fee = zeroMoney();
        }

        if (fee.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现手续费配置不合法"
            );
        }

        BigDecimal actualArrival =
                amount.subtract(fee)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        if (actualArrival.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "实际到账金额必须大于0"
            );
        }

        if (wallet.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "钱包版本号不能为空"
            );
        }

        BigDecimal availableBefore =
                safeMoney(
                        wallet.getAvailableBalance()
                );

        BigDecimal frozenBefore =
                safeMoney(
                        wallet.getFrozenBalance()
                );

        BigDecimal availableAfter =
                availableBefore.subtract(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        BigDecimal frozenAfter =
                frozenBefore.add(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        LocalDateTime now =
                LocalDateTime.now();

        String accountNo =
                trimToNull(
                        applyDTO.getAccountNo()
                );

        WithdrawRecord withdraw =
                new WithdrawRecord();

        withdraw.setSchoolId(user.getSchoolId());
        withdraw.setCampusId(user.getCampusId());

        withdraw.setWithdrawNo(
                WithdrawNoGenerator.withdrawNo()
        );

        withdraw.setRequestId(
                applyDTO.getRequestId()
        );

        withdraw.setUserId(userId);
        withdraw.setWalletId(wallet.getId());

        withdraw.setWithdrawAmount(amount);
        withdraw.setWithdrawFee(fee);
        withdraw.setActualArrivalAmount(
                actualArrival
        );

        withdraw.setWithdrawAccountType(
                applyDTO.getWithdrawAccountType()
        );

        withdraw.setAccountName(
                applyDTO.getAccountName()
        );

        withdraw.setAccountNoMasked(
                maskAccountNo(
                        applyDTO.getWithdrawAccountType(),
                        accountNo
                )
        );

        withdraw.setAccountNoEncrypted(
                accountCipher.encrypt(accountNo)
        );

        withdraw.setWithdrawStatus(
                WithdrawStatusEnum.PENDING.getCode()
        );

        withdraw.setVersion(0);
        withdraw.setCreateTime(now);
        withdraw.setUpdateTime(now);
        withdraw.setCreateUser(userId);
        withdraw.setUpdateUser(userId);
        withdraw.setDeleted(NOT_DELETED);

        /*
         * 先创建提现记录。
         *
         * 后续钱包更新失败时，
         * 整个事务会回滚，提现记录也不会保留。
         */
        try {
            int insertRows =
                    withdrawRecordMapper.insert(
                            withdraw
                    );

            if (insertRows != 1
                    || withdraw.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "提现申请保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.DATA_EXISTS,
                    "该提现请求已提交，请勿重复操作"
            );
        }

        /*
         * 条件更新钱包：
         *
         * 1. 钱包属于当前用户；
         * 2. 钱包状态正常；
         * 3. version 未变化；
         * 4. available_balance >= 提现金额。
         *
         * version 和余额条件同时存在，
         * 防止并发提现导致余额超扣。
         */
        LambdaUpdateWrapper<WalletAccount> walletWrapper =
                new LambdaUpdateWrapper<>();

        walletWrapper.eq(
                WalletAccount::getId,
                wallet.getId()
        );

        walletWrapper.eq(
                WalletAccount::getUserId,
                userId
        );

        walletWrapper.eq(
                WalletAccount::getAccountStatus,
                WALLET_STATUS_NORMAL
        );

        walletWrapper.eq(
                WalletAccount::getVersion,
                wallet.getVersion()
        );

        walletWrapper.ge(
                WalletAccount::getAvailableBalance,
                amount
        );

        walletWrapper.set(
                WalletAccount::getAvailableBalance,
                availableAfter
        );

        walletWrapper.set(
                WalletAccount::getFrozenBalance,
                frozenAfter
        );

        walletWrapper.set(
                WalletAccount::getUpdateTime,
                now
        );

        walletWrapper.set(
                WalletAccount::getUpdateUser,
                userId
        );

        walletWrapper.setSql(
                "version = version + 1"
        );

        int walletRows =
                walletAccountMapper.update(
                        null,
                        walletWrapper
                );

        if (walletRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.WALLET_BALANCE_NOT_ENOUGH,
                    "钱包余额不足或钱包状态已发生变化"
            );
        }

        /*
         * 保存提现冻结钱包流水。
         */
        WalletFlow walletFlow =
                new WalletFlow();

        walletFlow.setSchoolId(user.getSchoolId());
        walletFlow.setCampusId(user.getCampusId());

        walletFlow.setFlowNo(
                WithdrawNoGenerator.walletFlowNo()
        );

        walletFlow.setWalletId(wallet.getId());
        walletFlow.setUserId(userId);

        walletFlow.setRelatedOrderId(null);
        walletFlow.setRelatedOrderNo(null);

        walletFlow.setRelatedWithdrawId(
                withdraw.getId()
        );

        walletFlow.setBizNo(
                withdraw.getWithdrawNo()
        );

        walletFlow.setIdempotentKey(
                "WITHDRAW:FREEZE:"
                        + withdraw.getWithdrawNo()
        );

        walletFlow.setFlowType(
                FLOW_TYPE_WITHDRAW_FREEZE
        );

        walletFlow.setDirection(
                FLOW_DIRECTION_FREEZE
        );

        walletFlow.setAmount(amount);

        walletFlow.setAvailableBefore(
                availableBefore
        );

        walletFlow.setAvailableAfter(
                availableAfter
        );

        walletFlow.setFrozenBefore(
                frozenBefore
        );

        walletFlow.setFrozenAfter(
                frozenAfter
        );

        walletFlow.setFlowStatus(
                FLOW_STATUS_SUCCESS
        );

        walletFlow.setRemark(
                "提交提现申请，冻结可用余额"
        );

        walletFlow.setCreateTime(now);
        walletFlow.setUpdateTime(now);
        walletFlow.setCreateUser(userId);
        walletFlow.setUpdateUser(userId);
        walletFlow.setDeleted(NOT_DELETED);

        try {
            int flowRows =
                    walletFlowMapper.insert(
                            walletFlow
                    );

            if (flowRows != 1
                    || walletFlow.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "提现冻结钱包流水保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现冻结钱包流水已存在"
            );
        }

        return toAppWithdrawVO(withdraw);
    }

    // =========================================================
    // 用户和钱包校验
    // =========================================================

    private Long getCurrentAppUserId() {

        StpKit.APP.checkLogin();

        Object loginId =
                StpKit.APP.getLoginId();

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
                    "登录身份不合法"
            );
        }
    }

    private SysUser getEnabledAppUser(
            Long userId) {

        SysUser user =
                sysUserMapper.selectById(userId);

        if (user == null
                || isDeleted(user.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND,
                    "用户不存在"
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED,
                    "用户已被禁用"
            );
        }

        return user;
    }

    /**
     * 校验用户已经通过跑腿员认证，
     * 且跑腿员档案处于正常状态。
     */
    private void checkCertifiedRunner(
            SysUser user) {

        if (!RunnerStatusEnum.CERTIFIED
                .getCode()
                .equals(user.getRunnerStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.RUNNER_NOT_CERTIFIED,
                    "只有已认证跑腿员可以申请提现"
            );
        }

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                user.getId()
        );

        wrapper.eq(
                RunnerProfile::getRunnerStatus,
                RUNNER_PROFILE_NORMAL
        );

        wrapper.last("LIMIT 1");

        RunnerProfile profile =
                runnerProfileMapper.selectOne(wrapper);

        if (profile == null) {
            throw new BusinessException(
                    ErrorCodeEnum.RUNNER_FROZEN,
                    "跑腿员档案不存在或已被冻结"
            );
        }
    }

    private WalletAccount getRequiredWallet(
            Long userId) {

        LambdaQueryWrapper<WalletAccount> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                WalletAccount::getUserId,
                userId
        );

        wrapper.last("LIMIT 1");

        WalletAccount wallet =
                walletAccountMapper.selectOne(wrapper);

        if (wallet == null
                || isDeleted(wallet.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.WALLET_NOT_FOUND,
                    "钱包账户不存在"
            );
        }

        if (!WALLET_STATUS_NORMAL.equals(
                wallet.getAccountStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.WALLET_FROZEN,
                    "钱包账户已被冻结或禁用"
            );
        }

        return wallet;
    }

    // =========================================================
    // 参数处理
    // =========================================================

    private void normalizeApplyDTO(
            WithdrawApplyDTO dto) {

        dto.setRequestId(
                trimToNull(dto.getRequestId())
        );

        dto.setAccountName(
                trimToNull(dto.getAccountName())
        );

        dto.setAccountNo(
                trimToNull(dto.getAccountNo())
        );

        if (dto.getWithdrawAmount() != null) {
            dto.setWithdrawAmount(
                    normalizeMoney(
                            dto.getWithdrawAmount()
                    )
            );
        }
    }

    private void validateApplyDTO(
            WithdrawApplyDTO dto) {

        if (!StringUtils.hasText(
                dto.getRequestId())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (!WithdrawAccountTypeEnum.isValid(
                dto.getWithdrawAccountType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现账户类型不合法"
            );
        }

        BigDecimal amount =
                dto.getWithdrawAmount();

        if (amount == null
                || amount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现金额必须大于0"
            );
        }

        BigDecimal min =
                normalizeMoney(minWithdrawAmount);

        BigDecimal max =
                normalizeMoney(maxWithdrawAmount);

        if (min != null
                && amount.compareTo(min) < 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现金额不能低于" + min
            );
        }

        if (max != null
                && amount.compareTo(max) > 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现金额不能高于" + max
            );
        }

        /*
         * 线下人工类型允许不填写账号。
         *
         * 微信、支付宝、银行卡必须填写
         * 收款人和收款账号。
         */
        if (!WithdrawAccountTypeEnum.MANUAL
                .getCode()
                .equals(dto.getWithdrawAccountType())) {

            if (!StringUtils.hasText(
                    dto.getAccountName())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "收款人姓名不能为空"
                );
            }

            if (!StringUtils.hasText(
                    dto.getAccountNo())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "收款账号不能为空"
                );
            }
        }
    }

    private void normalizePageQuery(
            AppWithdrawPageQueryDTO queryDTO) {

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

        if (queryDTO.getPageSize() > 100) {
            queryDTO.setPageSize(100L);
        }
    }

    private void validatePageQuery(
            AppWithdrawPageQueryDTO queryDTO) {

        if (queryDTO.getWithdrawStatus() != null
                && !WithdrawStatusEnum.isValid(
                queryDTO.getWithdrawStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现状态不合法"
            );
        }

        if (queryDTO.getBeginTime() != null
                && queryDTO.getEndTime() != null
                && queryDTO.getBeginTime()
                .isAfter(queryDTO.getEndTime())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "开始时间不能晚于结束时间"
            );
        }
    }

    // =========================================================
    // VO 和工具方法
    // =========================================================

    private AppWithdrawVO toAppWithdrawVO(
            WithdrawRecord record) {

        return AppWithdrawVO.builder()
                .withdrawId(record.getId())
                .withdrawNo(record.getWithdrawNo())
                .userId(record.getUserId())
                .withdrawAmount(
                        record.getWithdrawAmount()
                )
                .withdrawFee(record.getWithdrawFee())
                .actualArrivalAmount(
                        record.getActualArrivalAmount()
                )
                .withdrawAccountType(
                        record.getWithdrawAccountType()
                )
                .withdrawAccountTypeText(
                        accountTypeText(
                                record.getWithdrawAccountType()
                        )
                )
                .accountName(record.getAccountName())
                .accountNoMasked(
                        record.getAccountNoMasked()
                )
                .withdrawStatus(
                        record.getWithdrawStatus()
                )
                .withdrawStatusText(
                        withdrawStatusText(
                                record.getWithdrawStatus()
                        )
                )
                .rejectReason(record.getRejectReason())
                .failReason(record.getFailReason())
                .auditTime(record.getAuditTime())
                .completeTime(record.getCompleteTime())
                .remark(record.getRemark())
                .createTime(record.getCreateTime())
                .updateTime(record.getUpdateTime())
                .build();
    }

    private String maskAccountNo(
            Integer accountType,
            String accountNo) {

        if (!StringUtils.hasText(accountNo)) {
            if (WithdrawAccountTypeEnum.MANUAL
                    .getCode()
                    .equals(accountType)) {

                return "线下人工";
            }

            return null;
        }

        String value = accountNo.trim();

        if (WithdrawAccountTypeEnum.BANK_CARD
                .getCode()
                .equals(accountType)) {

            if (value.length() <= 4) {
                return "****";
            }

            return "**** **** **** "
                    + value.substring(
                    value.length() - 4
            );
        }

        if (value.length() <= 4) {
            return "****";
        }

        return value.substring(0, 2)
                + "****"
                + value.substring(
                value.length() - 2
        );
    }

    private String accountTypeText(Integer code) {
        if (code == null) {
            return "-";
        }

        for (WithdrawAccountTypeEnum item
                : WithdrawAccountTypeEnum.values()) {

            if (item.getCode().equals(code)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String withdrawStatusText(
            Integer code) {

        if (code == null) {
            return "-";
        }

        for (WithdrawStatusEnum item
                : WithdrawStatusEnum.values()) {

            if (item.getCode().equals(code)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private BigDecimal normalizeMoney(
            BigDecimal value) {

        return value == null
                ? null
                : value.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private BigDecimal safeMoney(
            BigDecimal value) {

        return value == null
                ? zeroMoney()
                : normalizeMoney(value);
    }

    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(
                2,
                RoundingMode.HALF_UP
        );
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

            byte[] bytes =
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat.of()
                    .formatHex(bytes);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现请求摘要生成失败"
            );
        }
    }
}