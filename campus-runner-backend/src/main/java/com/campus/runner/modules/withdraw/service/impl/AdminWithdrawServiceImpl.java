package com.campus.runner.modules.withdraw.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.context.TraceIdContext;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.log.entity.AdminOperationLog;
import com.campus.runner.modules.log.mapper.AdminOperationLogMapper;
import com.campus.runner.modules.message.entity.NotifyMessage;
import com.campus.runner.modules.message.mapper.NotifyMessageMapper;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.entity.WalletFlow;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import com.campus.runner.modules.wallet.mapper.WalletFlowMapper;
import com.campus.runner.modules.withdraw.dto.AdminWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApproveDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawRejectDTO;
import com.campus.runner.modules.withdraw.entity.WithdrawRecord;
import com.campus.runner.modules.withdraw.enums.WithdrawAccountTypeEnum;
import com.campus.runner.modules.withdraw.enums.WithdrawStatusEnum;
import com.campus.runner.modules.withdraw.mapper.WithdrawRecordMapper;
import com.campus.runner.modules.withdraw.service.AdminWithdrawService;
import com.campus.runner.modules.withdraw.support.WithdrawNoGenerator;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawDetailVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawOperationVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawPageVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 管理端提现服务实现。
 *
 * 本类独立完成：
 * 1. 管理员身份校验；
 * 2. 学校和校区数据权限；
 * 3. 提现列表和详情查询；
 * 4. 提现审核幂等；
 * 5. 提现记录乐观锁；
 * 6. 钱包乐观锁和冻结余额校验；
 * 7. 钱包流水；
 * 8. 管理员审计日志；
 * 9. 用户站内消息。
 *
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
public class AdminWithdrawServiceImpl
        implements AdminWithdrawService {

    private static final Long NOT_DELETED = 0L;

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    /**
     * 提现成功钱包流水类型。
     */
    private static final Integer FLOW_TYPE_WITHDRAW_SUCCESS = 3;

    /**
     * 提现拒绝退回钱包流水类型。
     */
    private static final Integer FLOW_TYPE_WITHDRAW_REJECT_RETURN = 4;

    /**
     * 支出方向。
     */
    private static final Integer FLOW_DIRECTION_EXPENSE = 2;

    /**
     * 解冻方向。
     */
    private static final Integer FLOW_DIRECTION_UNFREEZE = 4;

    private static final Integer FLOW_STATUS_SUCCESS = 1;

    /**
     * 消息接收人为小程序用户。
     */
    private static final Integer MESSAGE_RECEIVER_APP = 1;

    /**
     * 提现消息。
     */
    private static final Integer MESSAGE_TYPE_WITHDRAW = 3;

    /**
     * 消息业务类型：提现。
     */
    private static final Integer MESSAGE_BIZ_WITHDRAW = 3;

    private static final String APPROVE_KEY_PREFIX =
            "ADMIN_WITHDRAW:APPROVE:";

    private static final String REJECT_KEY_PREFIX =
            "ADMIN_WITHDRAW:REJECT:";

    private final WithdrawRecordMapper withdrawRecordMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletFlowMapper walletFlowMapper;
    private final AdminUserMapper adminUserMapper;
    private final NotifyMessageMapper notifyMessageMapper;
    private final AdminOperationLogMapper adminOperationLogMapper;
    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    // =========================================================
    // 1. 提现列表
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public PageResult<AdminWithdrawPageVO> pageWithdraws(
            AdminWithdrawPageQueryDTO queryDTO) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<WithdrawRecord> wrapper =
                new LambdaQueryWrapper<>();

        applyDataScope(
                wrapper,
                admin,
                queryDTO
        );

        if (StringUtils.hasText(
                queryDTO.getWithdrawNo())) {

            wrapper.eq(
                    WithdrawRecord::getWithdrawNo,
                    queryDTO.getWithdrawNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    WithdrawRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getWalletId() != null) {
            wrapper.eq(
                    WithdrawRecord::getWalletId,
                    queryDTO.getWalletId()
            );
        }

        if (queryDTO.getWithdrawStatus() != null) {
            wrapper.eq(
                    WithdrawRecord::getWithdrawStatus,
                    queryDTO.getWithdrawStatus()
            );
        }

        if (queryDTO.getWithdrawAccountType() != null) {
            wrapper.eq(
                    WithdrawRecord::getWithdrawAccountType,
                    queryDTO.getWithdrawAccountType()
            );
        }

        if (queryDTO.getAuditUser() != null) {
            wrapper.eq(
                    WithdrawRecord::getAuditUser,
                    queryDTO.getAuditUser()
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

        List<AdminWithdrawPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAdminPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 2. 提现详情
    // =========================================================

    @Override
    @Transactional(readOnly = true)
    public AdminWithdrawDetailVO getWithdrawDetail(
            Long withdrawId) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        WithdrawRecord withdraw =
                getExistingWithdraw(withdrawId);

        checkDataPermission(
                admin,
                withdraw
        );

        return toAdminDetailVO(withdraw);
    }

    // =========================================================
    // 3. 审核通过
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminWithdrawOperationVO approveWithdraw(
            Long withdrawId,
            WithdrawApproveDTO approveDTO) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        normalizeApproveDTO(approveDTO);

        WithdrawRecord withdraw =
                getExistingWithdraw(withdrawId);

        checkDataPermission(admin, withdraw);

        String idempotentKey =
                APPROVE_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + withdrawId
                        + ":"
                        + approveDTO.getRequestId();

        Map<String, Object> params =
                new TreeMap<>();

        params.put(
                "operationType",
                "ADMIN_WITHDRAW_APPROVE"
        );
        params.put("adminId", admin.getId());
        params.put("withdrawId", withdrawId);
        params.put("remark", approveDTO.getRemark());

        String requestHash =
                buildRequestHash(params);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .WITHDRAW_AUDIT
                        .getCode(),
                withdraw.getId(),
                withdraw.getWithdrawNo(),
                requestHash,
                null,
                admin.getId(),
                AdminWithdrawOperationVO.class,
                () -> doApproveWithdraw(
                        admin,
                        withdraw,
                        approveDTO
                )
        );
    }

    private AdminWithdrawOperationVO doApproveWithdraw(
            AdminUser admin,
            WithdrawRecord withdraw,
            WithdrawApproveDTO approveDTO) {

        checkPendingWithdraw(withdraw);

        WalletAccount wallet =
                getRequiredWallet(withdraw);

        BigDecimal amount =
                normalizeMoney(
                        withdraw.getWithdrawAmount()
                );

        BigDecimal availableBefore =
                safeMoney(
                        wallet.getAvailableBalance()
                );

        BigDecimal frozenBefore =
                safeMoney(
                        wallet.getFrozenBalance()
                );

        BigDecimal totalWithdrawBefore =
                safeMoney(
                        wallet.getTotalWithdraw()
                );

        BigDecimal frozenAfter =
                frozenBefore.subtract(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        BigDecimal totalWithdrawAfter =
                totalWithdrawBefore.add(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        LocalDateTime now =
                LocalDateTime.now();

        String transferNo =
                WithdrawNoGenerator.transferNo();

        /*
         * 先条件更新提现记录。
         *
         * 两个管理员同时操作时：
         * 只有 status=0 且 version 匹配的请求成功。
         */
        LambdaUpdateWrapper<WithdrawRecord> withdrawWrapper =
                new LambdaUpdateWrapper<>();

        withdrawWrapper.eq(
                WithdrawRecord::getId,
                withdraw.getId()
        );

        withdrawWrapper.eq(
                WithdrawRecord::getWithdrawStatus,
                WithdrawStatusEnum.PENDING.getCode()
        );

        withdrawWrapper.eq(
                WithdrawRecord::getVersion,
                withdraw.getVersion()
        );

        withdrawWrapper.set(
                WithdrawRecord::getWithdrawStatus,
                WithdrawStatusEnum.SUCCESS.getCode()
        );

        withdrawWrapper.set(
                WithdrawRecord::getTransferNo,
                transferNo
        );

        withdrawWrapper.set(
                WithdrawRecord::getAuditUser,
                admin.getId()
        );

        withdrawWrapper.set(
                WithdrawRecord::getAuditTime,
                now
        );

        withdrawWrapper.set(
                WithdrawRecord::getCompleteTime,
                now
        );

        withdrawWrapper.set(
                WithdrawRecord::getRemark,
                approveDTO.getRemark()
        );

        withdrawWrapper.set(
                WithdrawRecord::getUpdateTime,
                now
        );

        withdrawWrapper.set(
                WithdrawRecord::getUpdateUser,
                admin.getId()
        );

        withdrawWrapper.setSql(
                "version = version + 1"
        );

        int withdrawRows =
                withdrawRecordMapper.update(
                        null,
                        withdrawWrapper
                );

        if (withdrawRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现状态已发生变化，无法审核通过"
            );
        }

        /*
         * 扣减冻结余额，并增加累计提现金额。
         *
         * 钱包即使之后被冻结，
         * 已经进入审核流程的提现仍应允许完成。
         */
        LambdaUpdateWrapper<WalletAccount> walletWrapper =
                new LambdaUpdateWrapper<>();

        walletWrapper.eq(
                WalletAccount::getId,
                wallet.getId()
        );

        walletWrapper.eq(
                WalletAccount::getUserId,
                withdraw.getUserId()
        );

        walletWrapper.eq(
                WalletAccount::getVersion,
                wallet.getVersion()
        );

        walletWrapper.ge(
                WalletAccount::getFrozenBalance,
                amount
        );

        walletWrapper.set(
                WalletAccount::getFrozenBalance,
                frozenAfter
        );

        walletWrapper.set(
                WalletAccount::getTotalWithdraw,
                totalWithdrawAfter
        );

        walletWrapper.set(
                WalletAccount::getUpdateTime,
                now
        );

        walletWrapper.set(
                WalletAccount::getUpdateUser,
                admin.getId()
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
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "钱包冻结余额不足或钱包状态已变化"
            );
        }

        WalletFlow flow =
                createWalletFlow(
                        withdraw,
                        wallet,
                        amount,
                        availableBefore,
                        availableBefore,
                        frozenBefore,
                        frozenAfter,
                        FLOW_TYPE_WITHDRAW_SUCCESS,
                        FLOW_DIRECTION_EXPENSE,
                        "提现审核通过，确认打款完成",
                        "WITHDRAW:SUCCESS:",
                        admin.getId(),
                        now
                );

        saveAuditLog(
                admin,
                withdraw,
                "审核通过提现",
                "{\"action\":\"APPROVE\",\"remark\":"
                        + safeJsonString(
                        approveDTO.getRemark()
                )
                        + "}",
                now
        );

        saveNotifyMessage(
                withdraw,
                "提现成功",
                "您的提现申请"
                        + withdraw.getWithdrawNo()
                        + "已审核通过，到账金额为"
                        + withdraw.getActualArrivalAmount()
                        + "元。",
                admin.getId(),
                now
        );

        return AdminWithdrawOperationVO.builder()
                .withdrawId(withdraw.getId())
                .withdrawNo(withdraw.getWithdrawNo())
                .userId(withdraw.getUserId())
                .walletId(withdraw.getWalletId())
                .walletFlowId(flow.getId())
                .withdrawAmount(amount)
                .withdrawStatus(
                        WithdrawStatusEnum.SUCCESS.getCode()
                )
                .withdrawStatusText(
                        WithdrawStatusEnum.SUCCESS.getDesc()
                )
                .transferNo(transferNo)
                .auditUser(admin.getId())
                .auditTime(now)
                .completeTime(now)
                .build();
    }

    // =========================================================
    // 4. 审核拒绝
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AdminWithdrawOperationVO rejectWithdraw(
            Long withdrawId,
            WithdrawRejectDTO rejectDTO) {

        AdminUser admin =
                getCurrentEnabledAdmin();

        normalizeRejectDTO(rejectDTO);

        WithdrawRecord withdraw =
                getExistingWithdraw(withdrawId);

        checkDataPermission(admin, withdraw);

        String idempotentKey =
                REJECT_KEY_PREFIX
                        + admin.getId()
                        + ":"
                        + withdrawId
                        + ":"
                        + rejectDTO.getRequestId();

        Map<String, Object> params =
                new TreeMap<>();

        params.put(
                "operationType",
                "ADMIN_WITHDRAW_REJECT"
        );
        params.put("adminId", admin.getId());
        params.put("withdrawId", withdrawId);
        params.put(
                "rejectReason",
                rejectDTO.getRejectReason()
        );

        String requestHash =
                buildRequestHash(params);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .WITHDRAW_AUDIT
                        .getCode(),
                withdraw.getId(),
                withdraw.getWithdrawNo(),
                requestHash,
                null,
                admin.getId(),
                AdminWithdrawOperationVO.class,
                () -> doRejectWithdraw(
                        admin,
                        withdraw,
                        rejectDTO
                )
        );
    }

    private AdminWithdrawOperationVO doRejectWithdraw(
            AdminUser admin,
            WithdrawRecord withdraw,
            WithdrawRejectDTO rejectDTO) {

        checkPendingWithdraw(withdraw);

        WalletAccount wallet =
                getRequiredWallet(withdraw);

        BigDecimal amount =
                normalizeMoney(
                        withdraw.getWithdrawAmount()
                );

        BigDecimal availableBefore =
                safeMoney(
                        wallet.getAvailableBalance()
                );

        BigDecimal frozenBefore =
                safeMoney(
                        wallet.getFrozenBalance()
                );

        BigDecimal availableAfter =
                availableBefore.add(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        BigDecimal frozenAfter =
                frozenBefore.subtract(amount)
                        .setScale(
                                2,
                                RoundingMode.HALF_UP
                        );

        LocalDateTime now =
                LocalDateTime.now();

        LambdaUpdateWrapper<WithdrawRecord> withdrawWrapper =
                new LambdaUpdateWrapper<>();

        withdrawWrapper.eq(
                WithdrawRecord::getId,
                withdraw.getId()
        );

        withdrawWrapper.eq(
                WithdrawRecord::getWithdrawStatus,
                WithdrawStatusEnum.PENDING.getCode()
        );

        withdrawWrapper.eq(
                WithdrawRecord::getVersion,
                withdraw.getVersion()
        );

        withdrawWrapper.set(
                WithdrawRecord::getWithdrawStatus,
                WithdrawStatusEnum.REJECTED.getCode()
        );

        withdrawWrapper.set(
                WithdrawRecord::getRejectReason,
                rejectDTO.getRejectReason()
        );

        withdrawWrapper.set(
                WithdrawRecord::getAuditUser,
                admin.getId()
        );

        withdrawWrapper.set(
                WithdrawRecord::getAuditTime,
                now
        );

        withdrawWrapper.set(
                WithdrawRecord::getUpdateTime,
                now
        );

        withdrawWrapper.set(
                WithdrawRecord::getUpdateUser,
                admin.getId()
        );

        withdrawWrapper.setSql(
                "version = version + 1"
        );

        int withdrawRows =
                withdrawRecordMapper.update(
                        null,
                        withdrawWrapper
                );

        if (withdrawRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现状态已发生变化，无法审核拒绝"
            );
        }

        /*
         * 冻结余额退回可用余额。
         *
         * totalWithdraw 不发生变化。
         */
        LambdaUpdateWrapper<WalletAccount> walletWrapper =
                new LambdaUpdateWrapper<>();

        walletWrapper.eq(
                WalletAccount::getId,
                wallet.getId()
        );

        walletWrapper.eq(
                WalletAccount::getUserId,
                withdraw.getUserId()
        );

        walletWrapper.eq(
                WalletAccount::getVersion,
                wallet.getVersion()
        );

        walletWrapper.ge(
                WalletAccount::getFrozenBalance,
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
                admin.getId()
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
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "钱包冻结余额不足或钱包状态已变化"
            );
        }

        WalletFlow flow =
                createWalletFlow(
                        withdraw,
                        wallet,
                        amount,
                        availableBefore,
                        availableAfter,
                        frozenBefore,
                        frozenAfter,
                        FLOW_TYPE_WITHDRAW_REJECT_RETURN,
                        FLOW_DIRECTION_UNFREEZE,
                        "提现审核拒绝，冻结金额退回可用余额",
                        "WITHDRAW:REJECT_RETURN:",
                        admin.getId(),
                        now
                );

        saveAuditLog(
                admin,
                withdraw,
                "审核拒绝提现",
                "{\"action\":\"REJECT\",\"rejectReason\":"
                        + safeJsonString(
                        rejectDTO.getRejectReason()
                )
                        + "}",
                now
        );

        saveNotifyMessage(
                withdraw,
                "提现申请被拒绝",
                "您的提现申请"
                        + withdraw.getWithdrawNo()
                        + "未通过审核，原因："
                        + rejectDTO.getRejectReason()
                        + "。冻结金额已退回可用余额。",
                admin.getId(),
                now
        );

        return AdminWithdrawOperationVO.builder()
                .withdrawId(withdraw.getId())
                .withdrawNo(withdraw.getWithdrawNo())
                .userId(withdraw.getUserId())
                .walletId(withdraw.getWalletId())
                .walletFlowId(flow.getId())
                .withdrawAmount(amount)
                .withdrawStatus(
                        WithdrawStatusEnum.REJECTED.getCode()
                )
                .withdrawStatusText(
                        WithdrawStatusEnum.REJECTED.getDesc()
                )
                .rejectReason(
                        rejectDTO.getRejectReason()
                )
                .auditUser(admin.getId())
                .auditTime(now)
                .completeTime(null)
                .build();
    }

    // =========================================================
    // 钱包流水、消息、审计日志
    // =========================================================

    private WalletFlow createWalletFlow(
            WithdrawRecord withdraw,
            WalletAccount wallet,
            BigDecimal amount,
            BigDecimal availableBefore,
            BigDecimal availableAfter,
            BigDecimal frozenBefore,
            BigDecimal frozenAfter,
            Integer flowType,
            Integer direction,
            String remark,
            String idempotentPrefix,
            Long operatorId,
            LocalDateTime now) {

        WalletFlow flow =
                new WalletFlow();

        flow.setSchoolId(withdraw.getSchoolId());
        flow.setCampusId(withdraw.getCampusId());

        flow.setFlowNo(
                WithdrawNoGenerator.walletFlowNo()
        );

        flow.setWalletId(wallet.getId());
        flow.setUserId(withdraw.getUserId());

        flow.setRelatedOrderId(null);
        flow.setRelatedOrderNo(null);
        flow.setRelatedWithdrawId(withdraw.getId());

        flow.setBizNo(withdraw.getWithdrawNo());

        flow.setIdempotentKey(
                idempotentPrefix
                        + withdraw.getWithdrawNo()
        );

        flow.setFlowType(flowType);
        flow.setDirection(direction);
        flow.setAmount(amount);

        flow.setAvailableBefore(availableBefore);
        flow.setAvailableAfter(availableAfter);
        flow.setFrozenBefore(frozenBefore);
        flow.setFrozenAfter(frozenAfter);

        flow.setFlowStatus(FLOW_STATUS_SUCCESS);
        flow.setRemark(remark);

        flow.setCreateTime(now);
        flow.setUpdateTime(now);
        flow.setCreateUser(operatorId);
        flow.setUpdateUser(operatorId);
        flow.setDeleted(NOT_DELETED);

        try {
            int rows =
                    walletFlowMapper.insert(flow);

            if (rows != 1
                    || flow.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "钱包流水保存失败"
                );
            }

            return flow;

        } catch (DuplicateKeyException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "该提现资金流水已存在"
            );
        }
    }

    private void saveNotifyMessage(
            WithdrawRecord withdraw,
            String title,
            String content,
            Long operatorId,
            LocalDateTime now) {

        NotifyMessage message =
                new NotifyMessage();

        message.setSchoolId(withdraw.getSchoolId());
        message.setCampusId(withdraw.getCampusId());

        message.setReceiverId(
                withdraw.getUserId()
        );

        message.setReceiverType(
                MESSAGE_RECEIVER_APP
        );

        message.setMessageType(
                MESSAGE_TYPE_WITHDRAW
        );

        message.setMessageTitle(title);
        message.setMessageContent(content);

        message.setBizType(
                MESSAGE_BIZ_WITHDRAW
        );

        message.setBizId(withdraw.getId());
        message.setBizNo(withdraw.getWithdrawNo());

        message.setReadStatus(0);
        message.setReadTime(null);

        message.setCreateTime(now);
        message.setUpdateTime(now);
        message.setCreateUser(operatorId);
        message.setUpdateUser(operatorId);
        message.setDeleted(NOT_DELETED);

        int rows =
                notifyMessageMapper.insert(message);

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现通知消息保存失败"
            );
        }
    }

    private void saveAuditLog(
            AdminUser admin,
            WithdrawRecord withdraw,
            String operationType,
            String requestParam,
            LocalDateTime now) {

        AdminOperationLog log =
                new AdminOperationLog();

        log.setSchoolId(withdraw.getSchoolId());
        log.setCampusId(withdraw.getCampusId());

        log.setAdminId(admin.getId());
        log.setAdminUsername(admin.getUsername());

        log.setModuleName("提现管理");
        log.setOperationType(operationType);

        log.setBizId(withdraw.getId());
        log.setBizNo(withdraw.getWithdrawNo());

        HttpServletRequest request =
                currentRequest();

        if (request != null) {
            log.setRequestMethod(
                    request.getMethod()
            );

            log.setRequestUri(
                    request.getRequestURI()
            );

            log.setRequestIp(
                    request.getRemoteAddr()
            );
        }

        /*
         * 这里只保存已经脱敏的操作参数，
         * 不保存收款账号明文或密文。
         */
        log.setRequestParam(requestParam);
        log.setResponseResult(
                "{\"success\":true}"
        );

        log.setSuccessFlag(1);
        log.setErrorMsg(null);
        log.setTraceId(
                TraceIdContext.getTraceId()
        );

        log.setOperationTime(now);
        log.setCreateTime(now);
        log.setUpdateTime(now);
        log.setCreateUser(admin.getId());
        log.setUpdateUser(admin.getId());
        log.setDeleted(NOT_DELETED);

        int rows =
                adminOperationLogMapper.insert(log);

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现审核日志保存失败"
            );
        }
    }

    // =========================================================
    // 管理员、数据权限和业务数据校验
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

    private WithdrawRecord getExistingWithdraw(
            Long withdrawId) {

        if (withdrawId == null
                || withdrawId <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现ID不合法"
            );
        }

        WithdrawRecord withdraw =
                withdrawRecordMapper.selectById(
                        withdrawId
                );

        if (withdraw == null
                || isDeleted(withdraw.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "提现记录不存在"
            );
        }

        return withdraw;
    }

    private WalletAccount getRequiredWallet(
            WithdrawRecord withdraw) {

        WalletAccount wallet =
                walletAccountMapper.selectById(
                        withdraw.getWalletId()
                );

        if (wallet == null
                || isDeleted(wallet.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.WALLET_NOT_FOUND,
                    "提现关联钱包不存在"
            );
        }

        if (!Objects.equals(
                wallet.getUserId(),
                withdraw.getUserId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现记录与钱包用户不一致"
            );
        }

        if (!Objects.equals(
                wallet.getSchoolId(),
                withdraw.getSchoolId())
                || !Objects.equals(
                wallet.getCampusId(),
                withdraw.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现记录与钱包校区不一致"
            );
        }

        if (wallet.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "钱包版本号不能为空"
            );
        }

        return wallet;
    }

    private void checkPendingWithdraw(
            WithdrawRecord withdraw) {

        if (withdraw.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现版本号不能为空"
            );
        }

        if (!WithdrawStatusEnum.PENDING
                .getCode()
                .equals(withdraw.getWithdrawStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有待审核提现可以处理"
            );
        }

        BigDecimal amount =
                normalizeMoney(
                        withdraw.getWithdrawAmount()
                );

        if (amount == null
                || amount.compareTo(
                BigDecimal.ZERO) <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现金额不合法"
            );
        }
    }

    private void applyDataScope(
            LambdaQueryWrapper<WithdrawRecord> wrapper,
            AdminUser admin,
            AdminWithdrawPageQueryDTO queryDTO) {

        if (SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {

            if (queryDTO.getSchoolId() != null) {
                wrapper.eq(
                        WithdrawRecord::getSchoolId,
                        queryDTO.getSchoolId()
                );
            }

            if (queryDTO.getCampusId() != null) {
                wrapper.eq(
                        WithdrawRecord::getCampusId,
                        queryDTO.getCampusId()
                );
            }

            return;
        }

        checkAdminSchoolCampus(admin);

        if (queryDTO.getSchoolId() != null
                && !Objects.equals(
                queryDTO.getSchoolId(),
                admin.getSchoolId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他学校的提现记录"
            );
        }

        if (queryDTO.getCampusId() != null
                && !Objects.equals(
                queryDTO.getCampusId(),
                admin.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他校区的提现记录"
            );
        }

        wrapper.eq(
                WithdrawRecord::getSchoolId,
                admin.getSchoolId()
        );

        wrapper.eq(
                WithdrawRecord::getCampusId,
                admin.getCampusId()
        );
    }

    private void checkDataPermission(
            AdminUser admin,
            WithdrawRecord withdraw) {

        if (SUPER_ADMIN_FLAG.equals(
                admin.getSuperAdminFlag())) {
            return;
        }

        checkAdminSchoolCampus(admin);

        if (!Objects.equals(
                admin.getSchoolId(),
                withdraw.getSchoolId())
                || !Objects.equals(
                admin.getCampusId(),
                withdraw.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限访问其他学校或校区的提现记录"
            );
        }
    }

    private void checkAdminSchoolCampus(
            AdminUser admin) {

        if (admin.getSchoolId() == null
                || admin.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }
    }

    // =========================================================
    // DTO 校验
    // =========================================================

    private void normalizeApproveDTO(
            WithdrawApproveDTO dto) {

        dto.setRequestId(
                trimRequired(
                        dto.getRequestId(),
                        "requestId不能为空"
                )
        );

        dto.setRemark(
                trimToNull(dto.getRemark())
        );
    }

    private void normalizeRejectDTO(
            WithdrawRejectDTO dto) {

        dto.setRequestId(
                trimRequired(
                        dto.getRequestId(),
                        "requestId不能为空"
                )
        );

        dto.setRejectReason(
                trimRequired(
                        dto.getRejectReason(),
                        "拒绝原因不能为空"
                )
        );
    }

    private void normalizePageQuery(
            AdminWithdrawPageQueryDTO queryDTO) {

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

        queryDTO.setWithdrawNo(
                trimToNull(
                        queryDTO.getWithdrawNo()
                )
        );
    }

    private void validatePageQuery(
            AdminWithdrawPageQueryDTO queryDTO) {

        validatePositiveId(
                queryDTO.getSchoolId(),
                "学校ID"
        );

        validatePositiveId(
                queryDTO.getCampusId(),
                "校区ID"
        );

        validatePositiveId(
                queryDTO.getUserId(),
                "用户ID"
        );

        validatePositiveId(
                queryDTO.getWalletId(),
                "钱包ID"
        );

        validatePositiveId(
                queryDTO.getAuditUser(),
                "审核管理员ID"
        );

        if (queryDTO.getWithdrawStatus() != null
                && !WithdrawStatusEnum.isValid(
                queryDTO.getWithdrawStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现状态不合法"
            );
        }

        if (queryDTO.getWithdrawAccountType() != null
                && !WithdrawAccountTypeEnum.isValid(
                queryDTO.getWithdrawAccountType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "提现账户类型不合法"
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
    // VO 转换
    // =========================================================

    private AdminWithdrawPageVO toAdminPageVO(
            WithdrawRecord record) {

        return AdminWithdrawPageVO.builder()
                .withdrawId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .withdrawNo(record.getWithdrawNo())
                .userId(record.getUserId())
                .walletId(record.getWalletId())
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
                .auditUser(record.getAuditUser())
                .auditTime(record.getAuditTime())
                .completeTime(record.getCompleteTime())
                .createTime(record.getCreateTime())
                .build();
    }

    private AdminWithdrawDetailVO toAdminDetailVO(
            WithdrawRecord record) {

        return AdminWithdrawDetailVO.builder()
                .withdrawId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .withdrawNo(record.getWithdrawNo())
                .requestId(record.getRequestId())
                .userId(record.getUserId())
                .walletId(record.getWalletId())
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
                .transferNo(record.getTransferNo())
                .thirdTransferId(
                        record.getThirdTransferId()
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
                .auditUser(record.getAuditUser())
                .auditTime(record.getAuditTime())
                .completeTime(record.getCompleteTime())
                .remark(record.getRemark())
                .version(record.getVersion())
                .createTime(record.getCreateTime())
                .updateTime(record.getUpdateTime())
                .build();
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

    // =========================================================
    // 通用工具
    // =========================================================

    private HttpServletRequest currentRequest() {

        if (!(RequestContextHolder
                .getRequestAttributes()
                instanceof ServletRequestAttributes attributes)) {

            return null;
        }

        return attributes.getRequest();
    }

    private String safeJsonString(
            String value) {

        if (value == null) {
            return "null";
        }

        try {
            return objectMapper.writeValueAsString(
                    value
            );
        } catch (JsonProcessingException exception) {
            return "\"\"";
        }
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

            return HexFormat.of().formatHex(
                    digest.digest(
                            json.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    )
            );

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "提现审核请求摘要生成失败"
            );
        }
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
                ? BigDecimal.ZERO.setScale(
                2,
                RoundingMode.HALF_UP
        )
                : normalizeMoney(value);
    }

    private String trimRequired(
            String value,
            String message) {

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    message
            );
        }

        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value)
                ? value.trim()
                : null;
    }

    private void validatePositiveId(
            Long value,
            String fieldName) {

        if (value != null && value <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    fieldName + "不合法"
            );
        }
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}