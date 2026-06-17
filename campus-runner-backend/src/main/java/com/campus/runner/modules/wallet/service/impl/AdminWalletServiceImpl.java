package com.campus.runner.modules.wallet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.wallet.dto.AdminWalletPageQueryDTO;
import com.campus.runner.modules.wallet.entity.WalletAccount;
import com.campus.runner.modules.wallet.enums.WalletAccountStatusEnum;
import com.campus.runner.modules.wallet.mapper.WalletAccountMapper;
import com.campus.runner.modules.wallet.service.AdminWalletService;
import com.campus.runner.modules.wallet.vo.AdminWalletPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 后台钱包账户服务实现。
 *
 * 本类独立负责：
 * 1. 管理员身份校验；
 * 2. 管理员状态校验；
 * 3. 学校、校区数据权限；
 * 4. 钱包账户分页；
 * 5. 参数校验；
 * 6. VO 转换。
 *
 * 不调用其他业务 Service 或公共数据权限 Support。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminWalletServiceImpl
        implements AdminWalletService {

    /**
     * 管理员正常状态。
     */
    private static final Integer ADMIN_STATUS_ENABLED = 1;

    /**
     * 超级管理员标识。
     */
    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private final WalletAccountMapper walletAccountMapper;

    private final AdminUserMapper adminUserMapper;

    /**
     * 分页查询钱包账户。
     */
    @Override
    public PageResult<AdminWalletPageVO> pageWallets(
            AdminWalletPageQueryDTO queryDTO) {

        /*
         * 1. 获取并校验管理员。
         */
        AdminUser adminUser =
                getCurrentEnabledAdmin();

        /*
         * 2. 规范化和校验参数。
         */
        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<WalletAccount> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 3. 应用本接口自己的管理员数据范围。
         */
        applyWalletDataScope(
                wrapper,
                adminUser,
                queryDTO
        );

        if (StringUtils.hasText(
                queryDTO.getAccountNo())) {

            wrapper.eq(
                    WalletAccount::getAccountNo,
                    queryDTO.getAccountNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    WalletAccount::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getAccountStatus() != null) {
            wrapper.eq(
                    WalletAccount::getAccountStatus,
                    queryDTO.getAccountStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    WalletAccount::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    WalletAccount::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                WalletAccount::getCreateTime
        );

        wrapper.orderByDesc(
                WalletAccount::getId
        );

        Page<WalletAccount> page =
                walletAccountMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminWalletPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAdminWalletPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    /**
     * 获取当前已登录且正常的管理员。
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
            adminId = Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "管理员登录身份不合法"
            );
        }

        AdminUser adminUser =
                adminUserMapper.selectById(adminId);

        if (adminUser == null
                || isDeleted(adminUser.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND,
                    "管理员不存在"
            );
        }

        if (!ADMIN_STATUS_ENABLED.equals(
                adminUser.getAdminStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED,
                    "管理员账号已被禁用"
            );
        }

        return adminUser;
    }

    /**
     * 应用钱包账户查询的数据范围。
     *
     * 普通管理员：
     * 只能查询自己学校、校区的钱包。
     *
     * 超级管理员：
     * 可以查询所有学校、校区，
     * 也可以传 schoolId、campusId 进行筛选。
     */
    private void applyWalletDataScope(
            LambdaQueryWrapper<WalletAccount> wrapper,
            AdminUser adminUser,
            AdminWalletPageQueryDTO queryDTO) {

        if (SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag())) {

            if (queryDTO.getSchoolId() != null) {
                wrapper.eq(
                        WalletAccount::getSchoolId,
                        queryDTO.getSchoolId()
                );
            }

            if (queryDTO.getCampusId() != null) {
                wrapper.eq(
                        WalletAccount::getCampusId,
                        queryDTO.getCampusId()
                );
            }

            return;
        }

        if (adminUser.getSchoolId() == null
                || adminUser.getCampusId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "管理员所属学校或校区信息不完整"
            );
        }

        if (queryDTO.getSchoolId() != null
                && !Objects.equals(
                queryDTO.getSchoolId(),
                adminUser.getSchoolId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他学校的钱包"
            );
        }

        if (queryDTO.getCampusId() != null
                && !Objects.equals(
                queryDTO.getCampusId(),
                adminUser.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他校区的钱包"
            );
        }

        wrapper.eq(
                WalletAccount::getSchoolId,
                adminUser.getSchoolId()
        );

        wrapper.eq(
                WalletAccount::getCampusId,
                adminUser.getCampusId()
        );
    }

    private void normalizePageQuery(
            AdminWalletPageQueryDTO queryDTO) {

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

        queryDTO.setAccountNo(
                trimToNull(
                        queryDTO.getAccountNo()
                )
        );
    }

    private void validatePageQuery(
            AdminWalletPageQueryDTO queryDTO) {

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

        if (queryDTO.getAccountStatus() != null
                && !isValidAccountStatus(
                queryDTO.getAccountStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "钱包账户状态不合法"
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

    private AdminWalletPageVO toAdminWalletPageVO(
            WalletAccount wallet) {

        return AdminWalletPageVO.builder()
                .walletId(wallet.getId())
                .schoolId(wallet.getSchoolId())
                .campusId(wallet.getCampusId())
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
                .version(wallet.getVersion())
                .createTime(wallet.getCreateTime())
                .updateTime(wallet.getUpdateTime())
                .build();
    }

    private boolean isValidAccountStatus(
            Integer value) {

        for (WalletAccountStatusEnum item
                : WalletAccountStatusEnum.values()) {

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

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}