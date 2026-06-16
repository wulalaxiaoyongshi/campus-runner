package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.order.dto.AdminOrderFundPageQueryDTO;
import com.campus.runner.modules.order.entity.OrderFundRecord;
import com.campus.runner.modules.order.enums.OrderFundStatusEnum;
import com.campus.runner.modules.order.mapper.OrderFundRecordMapper;
import com.campus.runner.modules.order.service.AdminOrderFundService;
import com.campus.runner.modules.order.support.AdminFinanceQuerySupport;
import com.campus.runner.modules.order.vo.AdminOrderFundPageVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端订单资金记录服务实现。
 *
 * 该接口只展示资金快照和资金状态，
 * 不允许通过查询接口修改任何资金数据。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminOrderFundServiceImpl
        implements AdminOrderFundService {

    private final OrderFundRecordMapper orderFundRecordMapper;

    private final AdminFinanceQuerySupport querySupport;

    @Override
    public PageResult<AdminOrderFundPageVO> pageOrderFunds(
            AdminOrderFundPageQueryDTO queryDTO) {

        AdminUser adminUser =
                querySupport.getCurrentEnabledAdmin();

        querySupport.normalizeAndValidate(queryDTO);

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<OrderFundRecord> wrapper =
                new LambdaQueryWrapper<>();

        querySupport.applyDataScope(
                wrapper,
                adminUser,
                queryDTO,
                OrderFundRecord::getSchoolId,
                OrderFundRecord::getCampusId
        );

        if (queryDTO.getOrderNo() != null) {
            wrapper.eq(
                    OrderFundRecord::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    OrderFundRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRunnerId() != null) {
            wrapper.eq(
                    OrderFundRecord::getRunnerId,
                    queryDTO.getRunnerId()
            );
        }

        if (queryDTO.getFundStatus() != null) {
            wrapper.eq(
                    OrderFundRecord::getFundStatus,
                    queryDTO.getFundStatus()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    OrderFundRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    OrderFundRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                OrderFundRecord::getCreateTime
        );

        wrapper.orderByDesc(
                OrderFundRecord::getId
        );

        IPage<OrderFundRecord> page =
                orderFundRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminOrderFundPageVO> records =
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
            AdminOrderFundPageQueryDTO queryDTO) {

        queryDTO.setOrderNo(
                querySupport.trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validateQuery(
            AdminOrderFundPageQueryDTO queryDTO) {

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

        if (queryDTO.getFundStatus() != null
                && !isValidFundStatus(
                queryDTO.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单资金状态不合法"
            );
        }
    }

    private AdminOrderFundPageVO toPageVO(
            OrderFundRecord record) {

        return AdminOrderFundPageVO.builder()
                .fundRecordId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .orderId(record.getOrderId())
                .orderNo(record.getOrderNo())
                .userId(record.getUserId())
                .runnerId(record.getRunnerId())
                .orderAmount(record.getOrderAmount())
                .frozenAmount(record.getFrozenAmount())
                .runnerIncomeAmount(
                        record.getRunnerIncomeAmount()
                )
                .platformCommissionAmount(
                        record.getPlatformCommissionAmount()
                )
                .commissionRateSnapshot(
                        record.getCommissionRateSnapshot()
                )
                .fundStatus(record.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                record.getFundStatus()
                        )
                )
                .freezeTime(record.getFreezeTime())
                .settleTime(record.getSettleTime())
                .refundTime(record.getRefundTime())
                .closeTime(record.getCloseTime())
                .version(record.getVersion())
                .createTime(record.getCreateTime())
                .updateTime(record.getUpdateTime())
                .build();
    }

    private boolean isValidFundStatus(Integer value) {

        for (OrderFundStatusEnum item
                : OrderFundStatusEnum.values()) {

            if (item.getCode().equals(value)
                    && !OrderFundStatusEnum.UNFROZEN
                    .getCode()
                    .equals(value)) {

                return true;
            }
        }

        return false;
    }

    private String fundStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (OrderFundStatusEnum item
                : OrderFundStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }
}