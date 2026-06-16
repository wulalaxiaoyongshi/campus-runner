package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.order.dto.AdminRefundPageQueryDTO;
import com.campus.runner.modules.order.service.AdminRefundService;
import com.campus.runner.modules.order.support.AdminFinanceQuerySupport;
import com.campus.runner.modules.order.vo.AdminRefundPageVO;
import com.campus.runner.modules.payment.entity.RefundRecord;
import com.campus.runner.modules.payment.enums.RefundChannelEnum;
import com.campus.runner.modules.payment.enums.RefundStatusEnum;
import com.campus.runner.modules.payment.mapper.RefundRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端退款流水服务实现。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminRefundServiceImpl
        implements AdminRefundService {

    private final RefundRecordMapper refundRecordMapper;

    private final AdminFinanceQuerySupport querySupport;

    @Override
    public PageResult<AdminRefundPageVO> pageRefunds(
            AdminRefundPageQueryDTO queryDTO) {

        AdminUser adminUser =
                querySupport.getCurrentEnabledAdmin();

        querySupport.normalizeAndValidate(queryDTO);

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<RefundRecord> wrapper =
                new LambdaQueryWrapper<>();

        querySupport.applyDataScope(
                wrapper,
                adminUser,
                queryDTO,
                RefundRecord::getSchoolId,
                RefundRecord::getCampusId
        );

        if (queryDTO.getRefundNo() != null) {
            wrapper.eq(
                    RefundRecord::getRefundNo,
                    queryDTO.getRefundNo()
            );
        }

        if (queryDTO.getOutRefundNo() != null) {
            wrapper.eq(
                    RefundRecord::getOutRefundNo,
                    queryDTO.getOutRefundNo()
            );
        }

        if (queryDTO.getOrderNo() != null) {
            wrapper.eq(
                    RefundRecord::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    RefundRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getRefundChannel() != null) {
            wrapper.eq(
                    RefundRecord::getRefundChannel,
                    queryDTO.getRefundChannel()
            );
        }

        if (queryDTO.getRefundStatus() != null) {
            wrapper.eq(
                    RefundRecord::getRefundStatus,
                    queryDTO.getRefundStatus()
            );
        }

        /*
         * 使用创建时间查询，可以覆盖处理中和失败退款。
         */
        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    RefundRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    RefundRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                RefundRecord::getCreateTime
        );

        wrapper.orderByDesc(
                RefundRecord::getId
        );

        IPage<RefundRecord> page =
                refundRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminRefundPageVO> records =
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
            AdminRefundPageQueryDTO queryDTO) {

        queryDTO.setRefundNo(
                querySupport.trimToNull(
                        queryDTO.getRefundNo()
                )
        );

        queryDTO.setOutRefundNo(
                querySupport.trimToNull(
                        queryDTO.getOutRefundNo()
                )
        );

        queryDTO.setOrderNo(
                querySupport.trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validateQuery(
            AdminRefundPageQueryDTO queryDTO) {

        if (queryDTO.getUserId() != null
                && queryDTO.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "退款用户ID不合法"
            );
        }

        if (queryDTO.getRefundChannel() != null
                && !isValidRefundChannel(
                queryDTO.getRefundChannel())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "退款渠道不合法"
            );
        }

        if (queryDTO.getRefundStatus() != null
                && !isValidRefundStatus(
                queryDTO.getRefundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "退款状态不合法"
            );
        }
    }

    private AdminRefundPageVO toPageVO(
            RefundRecord record) {

        return AdminRefundPageVO.builder()
                .refundId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .refundNo(record.getRefundNo())
                .outRefundNo(record.getOutRefundNo())
                .orderId(record.getOrderId())
                .orderNo(record.getOrderNo())
                .paymentId(record.getPaymentId())
                .payNo(record.getPayNo())
                .userId(record.getUserId())
                .refundChannel(record.getRefundChannel())
                .refundChannelText(
                        refundChannelText(
                                record.getRefundChannel()
                        )
                )
                .refundAmount(record.getRefundAmount())
                .refundStatus(record.getRefundStatus())
                .refundStatusText(
                        refundStatusText(
                                record.getRefundStatus()
                        )
                )
                .refundReason(record.getRefundReason())
                .requestId(record.getRequestId())
                .transactionRefundId(
                        record.getTransactionRefundId()
                )
                .notifyStatus(record.getNotifyStatus())
                .notifyCount(record.getNotifyCount())
                .lastNotifyTime(record.getLastNotifyTime())
                .refundTime(record.getRefundTime())
                .createTime(record.getCreateTime())
                .build();
    }

    private boolean isValidRefundChannel(Integer value) {

        for (RefundChannelEnum item
                : RefundChannelEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private boolean isValidRefundStatus(Integer value) {

        for (RefundStatusEnum item
                : RefundStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private String refundChannelText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (RefundChannelEnum item
                : RefundChannelEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String refundStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (RefundStatusEnum item
                : RefundStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }
}