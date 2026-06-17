package com.campus.runner.modules.wallet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.campus.runner.modules.wallet.dto.AppWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.entity.WalletFlow;
import com.campus.runner.modules.wallet.enums.WalletAccountStatusEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowDirectionEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowStatusEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowTypeEnum;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import com.campus.runner.modules.wallet.mapper.WalletFlowMapper;
import com.campus.runner.modules.wallet.service.AppWalletService;
import com.campus.runner.modules.wallet.vo.AppWalletFlowVO;
import com.campus.runner.modules.wallet.vo.AppWalletVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 小程序钱包服务实现。
 *
 * 本类独立负责：
 * 1. 获取当前小程序用户；
 * 2. 校验小程序用户状态；
 * 3. 查询当前用户钱包；
 * 4. 查询当前用户钱包流水；
 * 5. 参数校验；
 * 6. VO 转换。
 *
 * 不调用其他业务 Service。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppWalletServiceImpl
        implements AppWalletService {

    private static final Long NOT_DELETED = 0L;

    private final WalletAccountMapper walletAccountMapper;

    private final WalletFlowMapper walletFlowMapper;

    private final SysUserMapper sysUserMapper;

    /**
     * 查询当前用户的钱包账户。
     */
    @Override
    public AppWalletVO getMyWallet() {

        /*
         * 1. 从 App 登录态获取用户 ID。
         *
         * 不能让前端提交 userId，
         * 否则可能越权查询其他用户钱包。
         */
        Long userId = getCurrentAppUserId();

        /*
         * 2. 校验用户存在且未被禁用。
         */
        getEnabledAppUser(userId);

        /*
         * 3. 根据 userId 查询唯一钱包。
         */
        WalletAccount wallet =
                getRequiredWalletByUserId(userId);

        /*
         * 4. 转换为小程序专用 VO。
         */
        return toAppWalletVO(wallet);
    }

    /**
     * 分页查询当前用户的钱包流水。
     */
    @Override
    public PageResult<AppWalletFlowVO> pageMyWalletFlows(
            AppWalletFlowPageQueryDTO queryDTO) {

        Long userId = getCurrentAppUserId();

        getEnabledAppUser(userId);

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        WalletAccount wallet =
                getRequiredWalletByUserId(userId);

        LambdaQueryWrapper<WalletFlow> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 同时校验 walletId 和 userId。
         *
         * 即使数据库中错误地把其他用户流水关联到该钱包，
         * 也不会返回给当前用户。
         */
        wrapper.eq(
                WalletFlow::getWalletId,
                wallet.getId()
        );

        wrapper.eq(
                WalletFlow::getUserId,
                userId
        );

        if (queryDTO.getFlowType() != null) {
            wrapper.eq(
                    WalletFlow::getFlowType,
                    queryDTO.getFlowType()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    WalletFlow::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    WalletFlow::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        /*
         * 使用时间和主键双重倒序，
         * 保证分页顺序稳定。
         */
        wrapper.orderByDesc(
                WalletFlow::getCreateTime
        );

        wrapper.orderByDesc(
                WalletFlow::getId
        );

        Page<WalletFlow> page =
                walletFlowMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AppWalletFlowVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAppWalletFlowVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    /**
     * 获取当前 App 用户 ID。
     */
    private Long getCurrentAppUserId() {

        StpKit.APP.checkLogin();

        Object loginId = StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        try {
            return Long.valueOf(loginId.toString());
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "登录身份不合法"
            );
        }
    }

    /**
     * 查询并校验当前用户。
     */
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
     * 根据用户 ID 查询钱包。
     *
     * 查询接口不自动创建钱包。
     * 如果用户存在但钱包不存在，应当作为数据异常处理。
     */
    private WalletAccount getRequiredWalletByUserId(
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
                    "钱包账户不存在，请联系管理员"
            );
        }

        return wallet;
    }

    /**
     * 规范化分页参数。
     */
    private void normalizePageQuery(
            AppWalletFlowPageQueryDTO queryDTO) {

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

    /**
     * 校验钱包流水查询参数。
     */
    private void validatePageQuery(
            AppWalletFlowPageQueryDTO queryDTO) {

        if (queryDTO.getFlowType() != null
                && !isValidFlowType(
                queryDTO.getFlowType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "钱包流水类型不合法"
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

    /**
     * 转换小程序钱包 VO。
     */
    private AppWalletVO toAppWalletVO(
            WalletAccount wallet) {

        return AppWalletVO.builder()
                .walletId(wallet.getId())
                .accountNo(wallet.getAccountNo())
                .userId(wallet.getUserId())
                .availableBalance(
                        wallet.getAvailableBalance()
                )
                .frozenBalance(
                        wallet.getFrozenBalance()
                )
                .totalIncome(
                        wallet.getTotalIncome()
                )
                .totalWithdraw(
                        wallet.getTotalWithdraw()
                )
                .accountStatus(
                        wallet.getAccountStatus()
                )
                .accountStatusText(
                        accountStatusText(
                                wallet.getAccountStatus()
                        )
                )
                .createTime(wallet.getCreateTime())
                .updateTime(wallet.getUpdateTime())
                .build();
    }

    /**
     * 转换小程序钱包流水 VO。
     */
    private AppWalletFlowVO toAppWalletFlowVO(
            WalletFlow flow) {

        return AppWalletFlowVO.builder()
                .flowId(flow.getId())
                .flowNo(flow.getFlowNo())
                .relatedOrderId(
                        flow.getRelatedOrderId()
                )
                .relatedOrderNo(
                        flow.getRelatedOrderNo()
                )
                .relatedWithdrawId(
                        flow.getRelatedWithdrawId()
                )
                .bizNo(flow.getBizNo())
                .flowType(flow.getFlowType())
                .flowTypeText(
                        flowTypeText(
                                flow.getFlowType()
                        )
                )
                .direction(flow.getDirection())
                .directionText(
                        directionText(
                                flow.getDirection()
                        )
                )
                .amount(flow.getAmount())
                .availableBefore(
                        flow.getAvailableBefore()
                )
                .availableAfter(
                        flow.getAvailableAfter()
                )
                .frozenBefore(
                        flow.getFrozenBefore()
                )
                .frozenAfter(
                        flow.getFrozenAfter()
                )
                .flowStatus(flow.getFlowStatus())
                .flowStatusText(
                        flowStatusText(
                                flow.getFlowStatus()
                        )
                )
                .remark(flow.getRemark())
                .createTime(flow.getCreateTime())
                .build();
    }

    private boolean isValidFlowType(
            Integer value) {

        for (WalletFlowTypeEnum item
                : WalletFlowTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private String accountStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (WalletAccountStatusEnum item
                : WalletAccountStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String flowTypeText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (WalletFlowTypeEnum item
                : WalletFlowTypeEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String directionText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (WalletFlowDirectionEnum item
                : WalletFlowDirectionEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String flowStatusText(
            Integer value) {

        if (value == null) {
            return "-";
        }

        for (WalletFlowStatusEnum item
                : WalletFlowStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}