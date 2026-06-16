package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.order.dto.AdminPlatformIncomePageQueryDTO;
import com.campus.runner.modules.order.entity.PlatformIncomeRecord;
import com.campus.runner.modules.order.enums.PlatformIncomeStatusEnum;
import com.campus.runner.modules.order.mapper.PlatformIncomeRecordMapper;
import com.campus.runner.modules.order.service.AdminPlatformIncomeService;
import com.campus.runner.modules.order.support.AdminFinanceQuerySupport;
import com.campus.runner.modules.order.vo.AdminPlatformIncomePageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端平台收入流水服务实现。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminPlatformIncomeServiceImpl
        implements AdminPlatformIncomeService {

    private final PlatformIncomeRecordMapper
            platformIncomeRecordMapper;

    private final AdminFinanceQuerySupport querySupport;

    @Override
    public PageResult<AdminPlatformIncomePageVO>
    pagePlatformIncomes(
            AdminPlatformIncomePageQueryDTO queryDTO) {

        AdminUser adminUser =
                querySupport.getCurrentEnabledAdmin();

        querySupport.normalizeAndValidate(queryDTO);

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<PlatformIncomeRecord> wrapper =
                new LambdaQueryWrapper<>();

        querySupport.applyDataScope(
                wrapper,
                adminUser,
                queryDTO,
                PlatformIncomeRecord::getSchoolId,
                PlatformIncomeRecord::getCampusId
        );

        if (queryDTO.getIncomeNo() != null) {
            wrapper.eq(
                    PlatformIncomeRecord::getIncomeNo,
                    queryDTO.getIncomeNo()
            );
        }

        if (queryDTO.getOrderNo() != null) {
            wrapper.eq(
                    PlatformIncomeRecord::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    PlatformIncomeRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    PlatformIncomeRecord::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (queryDTO.getIncomeStatus() != null) {
            wrapper.eq(
                    PlatformIncomeRecord::getIncomeStatus,
                    queryDTO.getIncomeStatus()
            );
        }

        /*
         * 平台收入的业务时间是 incomeTime，
         * 因此时间范围按收入入账时间查询。
         */
        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    PlatformIncomeRecord::getIncomeTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    PlatformIncomeRecord::getIncomeTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                PlatformIncomeRecord::getIncomeTime
        );

        wrapper.orderByDesc(
                PlatformIncomeRecord::getId
        );

        IPage<PlatformIncomeRecord> page =
                platformIncomeRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminPlatformIncomePageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    private void normalizeQuery(
            AdminPlatformIncomePageQueryDTO queryDTO) {

        queryDTO.setIncomeNo(
                querySupport.trimToNull(
                        queryDTO.getIncomeNo()
                )
        );

        queryDTO.setOrderNo(
                querySupport.trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validateQuery(
            AdminPlatformIncomePageQueryDTO queryDTO) {

        if (queryDTO.getUserId() != null
                && queryDTO.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "下单用户ID不合法"
            );
        }

        if (queryDTO.getRunnerId() != null
                && queryDTO.getRunnerId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "跑腿员ID不合法"
            );
        }

        if (queryDTO.getIncomeStatus() != null
                && !isValidIncomeStatus(
                queryDTO.getIncomeStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "平台收入状态不合法"
            );
        }
    }

    private AdminPlatformIncomePageVO toPageVO(
            PlatformIncomeRecord record) {

        return AdminPlatformIncomePageVO.builder()
                .platformIncomeId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .incomeNo(record.getIncomeNo())
                .orderId(record.getOrderId())
                .orderNo(record.getOrderNo())
                .userId(record.getUserId())
                .runnerId(record.getRunnerId())
                .orderAmount(record.getOrderAmount())
                .commissionRate(record.getCommissionRate())
                .incomeAmount(record.getIncomeAmount())
                .incomeStatus(record.getIncomeStatus())
                .incomeStatusText(
                        incomeStatusText(
                                record.getIncomeStatus()
                        )
                )
                .incomeTime(record.getIncomeTime())
                .remark(record.getRemark())
                .createTime(record.getCreateTime())
                .build();
    }

    private boolean isValidIncomeStatus(Integer value) {

        for (PlatformIncomeStatusEnum item
                : PlatformIncomeStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private String incomeStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (PlatformIncomeStatusEnum item
                : PlatformIncomeStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }
}