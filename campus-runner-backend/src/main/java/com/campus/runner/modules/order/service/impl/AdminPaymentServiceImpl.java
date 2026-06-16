package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.order.dto.AdminPaymentPageQueryDTO;
import com.campus.runner.modules.order.service.AdminPaymentService;
import com.campus.runner.modules.order.support.AdminFinanceQuerySupport;
import com.campus.runner.modules.order.vo.AdminPaymentPageVO;
import com.campus.runner.modules.payment.entity.PaymentRecord;
import com.campus.runner.modules.payment.enums.PaymentChannelEnum;
import com.campus.runner.modules.payment.enums.PaymentStatusEnum;
import com.campus.runner.modules.payment.mapper.PaymentRecordMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 管理端支付流水服务实现。
 *
 * 本服务只查询数据：
 * 1. 不修改支付状态；
 * 2. 不需要请求幂等；
 * 3. 不需要乐观锁；
 * 4. 使用只读事务。
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminPaymentServiceImpl
        implements AdminPaymentService {

    private final PaymentRecordMapper paymentRecordMapper;

    private final AdminFinanceQuerySupport querySupport;

    @Override
    public PageResult<AdminPaymentPageVO> pagePayments(
            AdminPaymentPageQueryDTO queryDTO) {

        /*
         * 1. 获取并校验管理员。
         */
        AdminUser adminUser =
                querySupport.getCurrentEnabledAdmin();

        /*
         * 2. 规范化和校验公共分页参数。
         */
        querySupport.normalizeAndValidate(queryDTO);

        normalizeQuery(queryDTO);
        validateQuery(queryDTO);

        LambdaQueryWrapper<PaymentRecord> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 3. 应用学校、校区数据权限。
         */
        querySupport.applyDataScope(
                wrapper,
                adminUser,
                queryDTO,
                PaymentRecord::getSchoolId,
                PaymentRecord::getCampusId
        );

        /*
         * 4. 精确匹配编号字段，可以利用数据库索引。
         */
        if (queryDTO.getPayNo() != null) {
            wrapper.eq(
                    PaymentRecord::getPayNo,
                    queryDTO.getPayNo()
            );
        }

        if (queryDTO.getOutTradeNo() != null) {
            wrapper.eq(
                    PaymentRecord::getOutTradeNo,
                    queryDTO.getOutTradeNo()
            );
        }

        if (queryDTO.getOrderNo() != null) {
            wrapper.eq(
                    PaymentRecord::getOrderNo,
                    queryDTO.getOrderNo()
            );
        }

        if (queryDTO.getUserId() != null) {
            wrapper.eq(
                    PaymentRecord::getUserId,
                    queryDTO.getUserId()
            );
        }

        if (queryDTO.getPayChannel() != null) {
            wrapper.eq(
                    PaymentRecord::getPayChannel,
                    queryDTO.getPayChannel()
            );
        }

        if (queryDTO.getPayStatus() != null) {
            wrapper.eq(
                    PaymentRecord::getPayStatus,
                    queryDTO.getPayStatus()
            );
        }

        /*
         * 时间范围按支付流水创建时间查询。
         *
         * 即使支付失败或关闭，没有 payTime，
         * 也仍然能够通过创建时间查询到。
         */
        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    PaymentRecord::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    PaymentRecord::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(
                PaymentRecord::getCreateTime
        );

        wrapper.orderByDesc(
                PaymentRecord::getId
        );

        IPage<PaymentRecord> page =
                paymentRecordMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<AdminPaymentPageVO> records =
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
            AdminPaymentPageQueryDTO queryDTO) {

        queryDTO.setPayNo(
                querySupport.trimToNull(
                        queryDTO.getPayNo()
                )
        );

        queryDTO.setOutTradeNo(
                querySupport.trimToNull(
                        queryDTO.getOutTradeNo()
                )
        );

        queryDTO.setOrderNo(
                querySupport.trimToNull(
                        queryDTO.getOrderNo()
                )
        );
    }

    private void validateQuery(
            AdminPaymentPageQueryDTO queryDTO) {

        if (queryDTO.getUserId() != null
                && queryDTO.getUserId() <= 0) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "支付用户ID不合法"
            );
        }

        if (queryDTO.getPayChannel() != null
                && !isValidPayChannel(
                queryDTO.getPayChannel())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "支付渠道不合法"
            );
        }

        if (queryDTO.getPayStatus() != null
                && !isValidPayStatus(
                queryDTO.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "支付状态不合法"
            );
        }
    }

    private AdminPaymentPageVO toPageVO(
            PaymentRecord record) {

        return AdminPaymentPageVO.builder()
                .paymentId(record.getId())
                .schoolId(record.getSchoolId())
                .campusId(record.getCampusId())
                .payNo(record.getPayNo())
                .outTradeNo(record.getOutTradeNo())
                .orderId(record.getOrderId())
                .orderNo(record.getOrderNo())
                .userId(record.getUserId())
                .payChannel(record.getPayChannel())
                .payChannelText(
                        payChannelText(
                                record.getPayChannel()
                        )
                )
                .payAmount(record.getPayAmount())
                .payStatus(record.getPayStatus())
                .payStatusText(
                        payStatusText(
                                record.getPayStatus()
                        )
                )
                .transactionId(record.getTransactionId())
                .requestId(record.getRequestId())
                .notifyStatus(record.getNotifyStatus())
                .notifyCount(record.getNotifyCount())
                .lastNotifyTime(record.getLastNotifyTime())
                .payTime(record.getPayTime())
                .expireTime(record.getExpireTime())
                .createTime(record.getCreateTime())
                .build();
    }

    private boolean isValidPayChannel(Integer value) {

        for (PaymentChannelEnum item
                : PaymentChannelEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private boolean isValidPayStatus(Integer value) {

        for (PaymentStatusEnum item
                : PaymentStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return true;
            }
        }

        return false;
    }

    private String payChannelText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (PaymentChannelEnum item
                : PaymentChannelEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String payStatusText(Integer value) {

        if (value == null) {
            return "-";
        }

        for (PaymentStatusEnum item
                : PaymentStatusEnum.values()) {

            if (item.getCode().equals(value)) {
                return item.getDesc();
            }
        }

        return "-";
    }
}