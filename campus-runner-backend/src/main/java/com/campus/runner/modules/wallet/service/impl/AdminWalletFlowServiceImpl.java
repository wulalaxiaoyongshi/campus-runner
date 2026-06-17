package com.campus.runner.modules.wallet.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.wallet.dto.AdminWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.entity.WalletFlow;
import com.campus.runner.modules.wallet.enums.WalletFlowDirectionEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowStatusEnum;
import com.campus.runner.modules.wallet.enums.WalletFlowTypeEnum;
import com.campus.runner.modules.wallet.mapper.WalletFlowMapper;
import com.campus.runner.modules.wallet.service.AdminWalletFlowService;
import com.campus.runner.modules.wallet.vo.AdminWalletFlowPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

/**
 * 后台钱包流水服务实现。
 *
 * 本类独立负责：
 * 1. 管理员身份校验；
 * 2. 管理员状态校验；
 * 3. 钱包流水数据权限；
 * 4. 钱包流水分页查询；
 * 5. 查询参数校验；
 * 6. VO 转换。
 *
 * 不调用 AdminWalletService，
 * 也不调用其他模块的业务 Service。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminWalletFlowServiceImpl
        implements AdminWalletFlowService {

    private static final Integer ADMIN_STATUS_ENABLED = 1;

    private static final Integer SUPER_ADMIN_FLAG = 1;

    private static final Long NOT_DELETED = 0L;

    private final WalletFlowMapper walletFlowMapper;

    private final AdminUserMapper adminUserMapper;

    /**
     * 分页查询钱包流水。
     */
    @Override
    public PageResult<AdminWalletFlowPageVO>
    pageWalletFlows(
            AdminWalletFlowPageQueryDTO queryDTO) {

        AdminUser adminUser =
                getCurrentEnabledAdmin();

        normalizePageQuery(queryDTO);
        validatePageQuery(queryDTO);

        LambdaQueryWrapper<WalletFlow> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 钱包流水查询独立应用数据范围。
         */
        applyWalletFlowDataScope(
                wrapper,
                adminUser,
                queryDTO
        );

        if (queryDTO.getWalletId() != null) {
            wrapper.eq(
                    WalletFlow::getWalletId,
                    queryDTO.getWalletId()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    WalletFlow::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (StringUtils.hasText(
                queryDTO.getBizNo())) {

            wrapper.eq(
                    WalletFlow::getBizNo,
                    queryDTO.getBizNo()
            );
        }

        if (queryDTO.getFlowType() != null) {
            wrapper.eq(
                    WalletFlow::getFlowType,
                    queryDTO.getFlowType()
            );
        }

        if (queryDTO.getDirection() != null) {
            wrapper.eq(
                    WalletFlow::getDirection,
                    queryDTO.getDirection()
            );
        }

        if (queryDTO.getFlowStatus() != null) {
            wrapper.eq(
                    WalletFlow::getFlowStatus,
                    queryDTO.getFlowStatus()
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

        List<AdminWalletFlowPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toAdminWalletFlowPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    /**
     * 获取当前已启用管理员。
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
     * 应用钱包流水数据范围。
     */
    private void applyWalletFlowDataScope(
            LambdaQueryWrapper<WalletFlow> wrapper,
            AdminUser adminUser,
            AdminWalletFlowPageQueryDTO queryDTO) {

        if (SUPER_ADMIN_FLAG.equals(
                adminUser.getSuperAdminFlag())) {

            if (queryDTO.getSchoolId() != null) {
                wrapper.eq(
                        WalletFlow::getSchoolId,
                        queryDTO.getSchoolId()
                );
            }

            if (queryDTO.getCampusId() != null) {
                wrapper.eq(
                        WalletFlow::getCampusId,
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
                    "无权限查询其他学校的钱包流水"
            );
        }

        if (queryDTO.getCampusId() != null
                && !Objects.equals(
                queryDTO.getCampusId(),
                adminUser.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限查询其他校区的钱包流水"
            );
        }

        wrapper.eq(
                WalletFlow::getSchoolId,
                adminUser.getSchoolId()
        );

        wrapper.eq(
                WalletFlow::getCampusId,
                adminUser.getCampusId()
        );
    }

    private void normalizePageQuery(
            AdminWalletFlowPageQueryDTO queryDTO) {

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

        queryDTO.setBizNo(
                trimToNull(
                        queryDTO.getBizNo()
                )
        );
    }

    private void validatePageQuery(
            AdminWalletFlowPageQueryDTO queryDTO) {

        validatePositiveId(
                queryDTO.getSchoolId(),
                "学校ID"
        );

        validatePositiveId(
                queryDTO.getCampusId(),
                "校区ID"
        );

        validatePositiveId(
                queryDTO.getWalletId(),
                "钱包ID"
        );

        validatePositiveId(
                queryDTO.getUserId(),
                "用户ID"
        );

        if (queryDTO.getFlowType() != null
                && !isValidFlowType(
                queryDTO.getFlowType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "钱包流水类型不合法"
            );
        }

        if (queryDTO.getDirection() != null
                && !isValidDirection(
                queryDTO.getDirection())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "资金方向不合法"
            );
        }

        if (queryDTO.getFlowStatus() != null
                && !isValidFlowStatus(
                queryDTO.getFlowStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "钱包流水状态不合法"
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

    private AdminWalletFlowPageVO
    toAdminWalletFlowPageVO(
            WalletFlow flow) {

        return AdminWalletFlowPageVO.builder()
                .flowId(flow.getId())
                .schoolId(flow.getSchoolId())
                .campusId(flow.getCampusId())
                .flowNo(flow.getFlowNo())
                .walletId(flow.getWalletId())
                .userId(flow.getUserId())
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
                .idempotentKey(
                        flow.getIdempotentKey()
                )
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

    private boolean isValidDirection(
            Integer value) {

        for (WalletFlowDirectionEnum item
                : WalletFlowDirectionEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private boolean isValidFlowStatus(
            Integer value) {

        for (WalletFlowStatusEnum item
                : WalletFlowStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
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