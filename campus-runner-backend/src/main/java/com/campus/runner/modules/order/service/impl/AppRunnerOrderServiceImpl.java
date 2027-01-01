package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.dispatch.service.DispatchRecommendationLifecycleService;
import com.campus.runner.modules.eta.service.EtaFeedbackService;
import com.campus.runner.modules.eta.service.EtaRecalculateEventService;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.dto.*;
import com.campus.runner.modules.order.entity.*;
import com.campus.runner.modules.order.enums.*;
import com.campus.runner.modules.order.mapper.*;
import com.campus.runner.modules.order.service.AppRunnerOrderService;
import com.campus.runner.modules.order.support.OrderNoGenerator;
import com.campus.runner.modules.order.vo.RunnerCancelRequestVO;
import com.campus.runner.modules.order.vo.RunnerOrderActionVO;
import com.campus.runner.modules.order.vo.RunnerOrderHallVO;
import com.campus.runner.modules.order.vo.RunnerOrderPageVO;
import com.campus.runner.modules.runner.entity.RunnerProfile;
import com.campus.runner.modules.runner.mapper.RunnerProfileMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.RunnerStatusEnum;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class AppRunnerOrderServiceImpl
        implements AppRunnerOrderService {

    private static final Integer RUNNER_STATUS_NORMAL = 1;
    private static final Integer CAN_ACCEPT_ORDER = 1;

    /**
     * file_resource.biz_type。
     */
    private static final Integer FILE_BIZ_PICKUP_PROOF = 3;
    private static final Integer FILE_BIZ_DELIVERED_PROOF = 4;

    /**
     * file_resource.uploader_type：
     * 1 表示小程序用户。
     */
    private static final Integer APP_FILE_UPLOADER_TYPE = 1;

    private static final String ACCEPT_KEY_PREFIX =
            "RUNNER_ORDER:ACCEPT:";
    private static final String PICKUP_KEY_PREFIX =
            "RUNNER_ORDER:PICKUP:";
    private static final String START_DELIVERY_KEY_PREFIX =
            "RUNNER_ORDER:START_DELIVERY:";
    private static final String DELIVERED_KEY_PREFIX =
            "RUNNER_ORDER:DELIVERED:";
    private static final String CANCEL_REQUEST_KEY_PREFIX =
            "RUNNER_ORDER:CANCEL_REQUEST:";

    private final CampusOrderMapper campusOrderMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final OrderCancelRequestMapper orderCancelRequestMapper;
    private final OrderFundRecordMapper orderFundRecordMapper;
    private final OrderProofMapper orderProofMapper;

    private final RunnerProfileMapper runnerProfileMapper;
    private final SysUserMapper sysUserMapper;
    private final FileResourceMapper fileResourceMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;
    private final EtaRecalculateEventService etaRecalculateEventService;
    /**
     * ETA 反馈闭环服务。
     *
     * 跑腿员标记送达后，
     * 回填 eta_prediction.actual_delivery_at 和 absolute_error_minutes。
     */
    private final EtaFeedbackService etaFeedbackService;

    private final DispatchRecommendationLifecycleService dispatchRecommendationLifecycleService;
    @org.springframework.beans.factory.annotation.Value("${campus.accept.batch-recommendations:false}")
    private boolean batchRecommendations;
    // =========================================================
    // 查询
    // =========================================================

    @Override
    public PageResult<RunnerOrderHallVO> pageOrderHall(
            RunnerOrderHallPageQueryDTO queryDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(true);

        normalizeHallPageQuery(queryDTO);

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        /*
         * 只展示当前学校和校区的订单。
         */
        wrapper.eq(
                CampusOrder::getSchoolId,
                runnerContext.profile().getSchoolId()
        );
        wrapper.eq(
                CampusOrder::getCampusId,
                runnerContext.profile().getCampusId()
        );

        /*
         * 只展示已支付、待接单、未被其他跑腿员接走的订单。
         */
        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_ACCEPT.getCode()
        );
        wrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );
        wrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );
        wrapper.isNull(CampusOrder::getRunnerId);

        /*
         * 不能接自己的订单。
         */
        wrapper.ne(
                CampusOrder::getUserId,
                runnerContext.userId()
        );

        if (queryDTO.getCategoryId() != null) {
            wrapper.eq(
                    CampusOrder::getCategoryId,
                    queryDTO.getCategoryId()
            );
        }

        if (queryDTO.getPickupLocationId() != null) {
            wrapper.eq(
                    CampusOrder::getPickupLocationId,
                    queryDTO.getPickupLocationId()
            );
        }

        if (queryDTO.getDeliveryLocationId() != null) {
            wrapper.eq(
                    CampusOrder::getDeliveryLocationId,
                    queryDTO.getDeliveryLocationId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    CampusOrder::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    CampusOrder::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByAsc(CampusOrder::getExpectDeliveryTime);
        wrapper.orderByAsc(CampusOrder::getCreateTime);
        wrapper.orderByAsc(CampusOrder::getId);

        IPage<CampusOrder> page =
                campusOrderMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RunnerOrderHallVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toRunnerOrderHallVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    @Override
    public PageResult<RunnerOrderPageVO> pageMyRunnerOrders(
            RunnerOrderPageQueryDTO queryDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(false);

        normalizeRunnerPageQuery(queryDTO);

        LambdaQueryWrapper<CampusOrder> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerContext.userId()
        );

        if (queryDTO.getOrderStatus() != null) {
            if (!OrderStatusEnum.isValid(
                    queryDTO.getOrderStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "订单状态不合法"
                );
            }

            wrapper.eq(
                    CampusOrder::getOrderStatus,
                    queryDTO.getOrderStatus()
            );
        }

        if (queryDTO.getCategoryId() != null) {
            wrapper.eq(
                    CampusOrder::getCategoryId,
                    queryDTO.getCategoryId()
            );
        }

        if (queryDTO.getBeginTime() != null) {
            wrapper.ge(
                    CampusOrder::getCreateTime,
                    queryDTO.getBeginTime()
            );
        }

        if (queryDTO.getEndTime() != null) {
            wrapper.le(
                    CampusOrder::getCreateTime,
                    queryDTO.getEndTime()
            );
        }

        wrapper.orderByDesc(CampusOrder::getCreateTime);
        wrapper.orderByDesc(CampusOrder::getId);

        IPage<CampusOrder> page =
                campusOrderMapper.selectPage(
                        new Page<>(
                                queryDTO.getPageNo(),
                                queryDTO.getPageSize()
                        ),
                        wrapper
                );

        List<RunnerOrderPageVO> records =
                page.getRecords()
                        .stream()
                        .map(this::toRunnerOrderPageVO)
                        .toList();

        return PageResult.of(
                records,
                page.getTotal(),
                queryDTO.getPageNo(),
                queryDTO.getPageSize()
        );
    }

    // =========================================================
    // 接单
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerOrderActionVO acceptOrder(
            Long orderId,
            RunnerOrderActionDTO actionDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(true);

        String requestId =
                normalizeRequestId(actionDTO.getRequestId());

        CampusOrder order = getExistingOrder(orderId);

        String idempotentKey =
                buildIdempotentKey(
                        ACCEPT_KEY_PREFIX,
                        runnerContext.userId(),
                        orderId,
                        requestId
                );

        String requestHash = buildRequestHash(
                Map.of(
                        "operationType", "RUNNER_ACCEPT",
                        "runnerId", runnerContext.userId(),
                        "orderId", orderId
                )
        );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_ORDER_OPERATION
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                runnerContext.userId(),
                RunnerOrderActionVO.class,
                () -> doAcceptOrder(
                        order,
                        runnerContext
                )
        );
    }

    private RunnerOrderActionVO doAcceptOrder(
            CampusOrder order,
            RunnerContext runnerContext) {

        Long runnerId = runnerContext.userId();

        if (Objects.equals(
                order.getRunnerId(),
                runnerId)) {

            if (OrderStatusEnum.ACCEPTED
                    .getCode()
                    .equals(order.getOrderStatus())) {

                return toRunnerOrderActionVO(
                        order,
                        "订单已由当前跑腿员接单"
                );
            }
        }

        if (order.getRunnerId() != null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单已被其他跑腿员接走"
            );
        }

        if (Objects.equals(order.getUserId(), runnerId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "不能接自己的订单"
            );
        }

        if (!OrderStatusEnum.WAIT_ACCEPT
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前订单状态不允许接单"
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单未支付，不能接单"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单资金未冻结，不能接单"
            );
        }

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> orderWrapper =
                new LambdaUpdateWrapper<>();

        orderWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );
        orderWrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );
        orderWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_ACCEPT.getCode()
        );
        orderWrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );
        orderWrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );
        orderWrapper.isNull(CampusOrder::getRunnerId);
        orderWrapper.ne(
                CampusOrder::getUserId,
                runnerId
        );

        orderWrapper.set(
                CampusOrder::getRunnerId,
                runnerId
        );
        orderWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.ACCEPTED.getCode()
        );
        orderWrapper.set(
                CampusOrder::getAcceptTime,
                now
        );
        orderWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );
        orderWrapper.set(
                CampusOrder::getUpdateUser,
                runnerId
        );
        orderWrapper.setSql("version = version + 1");

        int orderRows =
                campusOrderMapper.update(
                        null,
                        orderWrapper
                );

        if (orderRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单已被接走或状态已发生变化"
            );
        }

        /*
         * 同步订单资金记录的 runner_id。
         */
        LambdaUpdateWrapper<OrderFundRecord> fundWrapper =
                new LambdaUpdateWrapper<>();

        fundWrapper.eq(
                OrderFundRecord::getOrderId,
                order.getId()
        );
        fundWrapper.eq(
                OrderFundRecord::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );
        fundWrapper.isNull(
                OrderFundRecord::getRunnerId
        );

        fundWrapper.set(
                OrderFundRecord::getRunnerId,
                runnerId
        );
        fundWrapper.set(
                OrderFundRecord::getUpdateTime,
                now
        );
        fundWrapper.set(
                OrderFundRecord::getUpdateUser,
                runnerId
        );
        fundWrapper.setSql("version = version + 1");

        int fundRows =
                orderFundRecordMapper.update(
                        null,
                        fundWrapper
                );

        if (fundRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单资金记录不存在或状态异常"
            );
        }

        /*
         * 累计接单数原子增加，避免并发覆盖。
         */
        LambdaUpdateWrapper<RunnerProfile> runnerWrapper =
                new LambdaUpdateWrapper<>();

        runnerWrapper.eq(
                RunnerProfile::getId,
                runnerContext.profile().getId()
        );
        runnerWrapper.eq(
                RunnerProfile::getRunnerStatus,
                RUNNER_STATUS_NORMAL
        );
        runnerWrapper.eq(
                RunnerProfile::getCanAcceptOrder,
                CAN_ACCEPT_ORDER
        );

        runnerWrapper.setSql(
                "total_orders = total_orders + 1"
        );
        runnerWrapper.set(
                RunnerProfile::getUpdateTime,
                now
        );
        runnerWrapper.set(
                RunnerProfile::getUpdateUser,
                runnerId
        );

        int runnerRows =
                runnerProfileMapper.update(
                        null,
                        runnerWrapper
                );

        if (runnerRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "跑腿员接单统计更新失败"
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_ACCEPT.getCode(),
                OrderStatusEnum.ACCEPTED.getCode(),
                OrderEventTypeEnum.ACCEPT_ORDER.getCode(),
                OrderOperatorTypeEnum.RUNNER.getCode(),
                runnerId,
                "跑腿员接单",
                null
        );
        /*
         * P07 ETA：
         * 跑腿员接单成功后，触发订单 ETA 重算。
         *
         * 此时 ETA 会从“取件点 -> 送达点”
         * 升级为“跑腿员当前位置 -> 取件点 -> 送达点”。
         *
         * 当前方法有 @Transactional，
         * 所以 outbox_event 会和订单接单状态同事务提交。
         */
        etaRecalculateEventService.publishOrderAcceptedEvent(
                updatedOrder,
                runnerId
        );
        /*
         * P08 推荐生命周期：
         * 跑腿员主动接单成功后：
         * 1. 当前跑腿员对应的推荐记录改成“已接单”。
         * 2. 其他跑腿员看到的同一订单推荐改成“已过期”。
         * 3. 清理该订单候选缓存。
         * 4. 清理相关跑腿员推荐缓存。
         */
        if (batchRecommendations) {
            dispatchRecommendationLifecycleService.afterRunnerAcceptedBatch(updatedOrder.getId(), runnerId);
        } else {
            dispatchRecommendationLifecycleService.afterOrderAssigned(updatedOrder.getId(), runnerId);
        }
        return toRunnerOrderActionVO(
                updatedOrder,
                "接单成功"
        );
    }

    // =========================================================
    // 取件
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerOrderActionVO pickupOrder(
            Long orderId,
            RunnerOrderProofDTO proofDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(false);

        normalizeProofDTO(proofDTO);

        CampusOrder order = getExistingOrder(orderId);

        String idempotentKey =
                buildIdempotentKey(
                        PICKUP_KEY_PREFIX,
                        runnerContext.userId(),
                        orderId,
                        proofDTO.getRequestId()
                );

        Map<String, Object> hashParams =
                new HashMap<>();

        hashParams.put(
                "operationType",
                "RUNNER_PICKUP"
        );
        hashParams.put(
                "runnerId",
                runnerContext.userId()
        );
        hashParams.put(
                "orderId",
                orderId
        );
        hashParams.put(
                "proofFileIds",
                proofDTO.getProofFileIds()
        );
        hashParams.put(
                "proofRemark",
                proofDTO.getProofRemark()
        );

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_ORDER_OPERATION
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                runnerContext.userId(),
                RunnerOrderActionVO.class,
                () -> doPickupOrder(
                        order,
                        runnerContext.userId(),
                        proofDTO
                )
        );
    }

    private RunnerOrderActionVO doPickupOrder(
            CampusOrder order,
            Long runnerId,
            RunnerOrderProofDTO proofDTO) {

        checkRunnerOwnsOrder(order, runnerId);

        if (OrderStatusEnum.PICKED_UP
                .getCode()
                .equals(order.getOrderStatus())) {

            return toRunnerOrderActionVO(
                    order,
                    "订单已标记取件"
            );
        }

        if (!OrderStatusEnum.ACCEPTED
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有已接单订单可以标记取件"
            );
        }

        List<Long> proofFileIds =
                validateProofFiles(
                        proofDTO.getProofFileIds(),
                        runnerId,
                        FILE_BIZ_PICKUP_PROOF
                );

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );
        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );
        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.ACCEPTED.getCode()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PICKED_UP.getCode()
        );
        wrapper.set(
                CampusOrder::getPickupTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateUser,
                runnerId
        );
        wrapper.setSql("version = version + 1");

        int rows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法标记取件"
            );
        }

        saveOrderProofs(
                order,
                proofFileIds,
                OrderProofTypeEnum.PICKUP.getCode(),
                runnerId,
                proofDTO.getProofRemark(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.ACCEPTED.getCode(),
                OrderStatusEnum.PICKED_UP.getCode(),
                OrderEventTypeEnum.PICKUP.getCode(),
                OrderOperatorTypeEnum.RUNNER.getCode(),
                runnerId,
                "跑腿员已取件",
                proofDTO.getProofRemark()
        );
        /*
         * P07 ETA：
         * 跑腿员取件成功后，触发 ETA 重算。
         *
         * 此时 ETA 不再需要计算取件前耗时，
         * 主要计算“当前位置 -> 送达点”。
         */
        etaRecalculateEventService.publishPickedUpEvent(
                updatedOrder,
                runnerId
        );
        return toRunnerOrderActionVO(
                updatedOrder,
                "标记取件成功"
        );
    }

    // =========================================================
    // 开始配送
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerOrderActionVO startDelivery(
            Long orderId,
            RunnerOrderActionDTO actionDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(false);

        String requestId =
                normalizeRequestId(actionDTO.getRequestId());

        CampusOrder order = getExistingOrder(orderId);

        String idempotentKey =
                buildIdempotentKey(
                        START_DELIVERY_KEY_PREFIX,
                        runnerContext.userId(),
                        orderId,
                        requestId
                );

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                "RUNNER_START_DELIVERY",
                                "runnerId",
                                runnerContext.userId(),
                                "orderId",
                                orderId
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_ORDER_OPERATION
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                runnerContext.userId(),
                RunnerOrderActionVO.class,
                () -> doStartDelivery(
                        order,
                        runnerContext.userId()
                )
        );
    }

    private RunnerOrderActionVO doStartDelivery(
            CampusOrder order,
            Long runnerId) {

        checkRunnerOwnsOrder(order, runnerId);

        if (OrderStatusEnum.DELIVERING
                .getCode()
                .equals(order.getOrderStatus())) {

            return toRunnerOrderActionVO(
                    order,
                    "订单已开始配送"
            );
        }

        if (!OrderStatusEnum.PICKED_UP
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有已取件订单可以开始配送"
            );
        }

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );
        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );
        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PICKED_UP.getCode()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.DELIVERING.getCode()
        );
        wrapper.set(
                CampusOrder::getDeliveryStartTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateUser,
                runnerId
        );
        wrapper.setSql("version = version + 1");

        int rows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法开始配送"
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.PICKED_UP.getCode(),
                OrderStatusEnum.DELIVERING.getCode(),
                OrderEventTypeEnum.START_DELIVERY.getCode(),
                OrderOperatorTypeEnum.RUNNER.getCode(),
                runnerId,
                "跑腿员开始配送",
                null
        );
        /*
         * P07 ETA：
         * 开始配送后触发 ETA 重算。
         *
         * 当前 EtaTriggerTypeEnum 里没有 START_DELIVERY，
         * 所以先用 MANUAL 触发。
         * 消费者会读取订单当前状态 DELIVERING，
         * 按配送中逻辑重新计算 ETA。
         */
        etaRecalculateEventService.publishManualEvent(
                updatedOrder,
                runnerId
        );
        return toRunnerOrderActionVO(
                updatedOrder,
                "开始配送成功"
        );
    }

    // =========================================================
    // 送达
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerOrderActionVO delivered(
            Long orderId,
            RunnerOrderProofDTO proofDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(false);

        normalizeProofDTO(proofDTO);

        CampusOrder order = getExistingOrder(orderId);

        String idempotentKey =
                buildIdempotentKey(
                        DELIVERED_KEY_PREFIX,
                        runnerContext.userId(),
                        orderId,
                        proofDTO.getRequestId()
                );

        Map<String, Object> hashParams =
                new HashMap<>();

        hashParams.put(
                "operationType",
                "RUNNER_DELIVERED"
        );
        hashParams.put(
                "runnerId",
                runnerContext.userId()
        );
        hashParams.put(
                "orderId",
                orderId
        );
        hashParams.put(
                "proofFileIds",
                proofDTO.getProofFileIds()
        );
        hashParams.put(
                "proofRemark",
                proofDTO.getProofRemark()
        );

        String requestHash =
                buildRequestHash(hashParams);

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_ORDER_OPERATION
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                runnerContext.userId(),
                RunnerOrderActionVO.class,
                () -> doDelivered(
                        order,
                        runnerContext.userId(),
                        proofDTO
                )
        );
    }

    private RunnerOrderActionVO doDelivered(
            CampusOrder order,
            Long runnerId,
            RunnerOrderProofDTO proofDTO) {

        checkRunnerOwnsOrder(order, runnerId);

        if (OrderStatusEnum.WAIT_CONFIRM
                .getCode()
                .equals(order.getOrderStatus())) {

            return toRunnerOrderActionVO(
                    order,
                    "订单已标记送达"
            );
        }

        if (!OrderStatusEnum.DELIVERING
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "只有配送中订单可以标记送达"
            );
        }

        List<Long> proofFileIds =
                validateProofFiles(
                        proofDTO.getProofFileIds(),
                        runnerId,
                        FILE_BIZ_DELIVERED_PROOF
                );

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );
        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );
        wrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.DELIVERING.getCode()
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );
        wrapper.set(
                CampusOrder::getDeliveredTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateUser,
                runnerId
        );
        wrapper.setSql("version = version + 1");

        int rows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法标记送达"
            );
        }

        saveOrderProofs(
                order,
                proofFileIds,
                OrderProofTypeEnum.DELIVERED.getCode(),
                runnerId,
                proofDTO.getProofRemark(),
                now
        );

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.DELIVERING.getCode(),
                OrderStatusEnum.WAIT_CONFIRM.getCode(),
                OrderEventTypeEnum.DELIVERED.getCode(),
                OrderOperatorTypeEnum.RUNNER.getCode(),
                runnerId,
                "跑腿员已送达",
                proofDTO.getProofRemark()
        );
        /*
         * P07 ETA：
         * 跑腿员标记送达后，回填 ETA 实际送达时间。
         *
         * 这里不是触发 ETA 重算。
         * 因为订单已经送达了，再预测已经没有意义。
         *
         * 这里要做的是：
         * 1. actual_delivery_at = updatedOrder.deliveredTime
         * 2. absolute_error_minutes = |预测送达时间 - 实际送达时间|
         * 3. 删除 Redis 最新 ETA 缓存
         *
         * 后续 ETA 回测任务会基于这些误差数据统计模型效果。
         */
        etaFeedbackService.fillActualDeliveryTime(
                updatedOrder,
                updatedOrder.getDeliveredTime(),
                runnerId
        );
        /*
         * 这里不进行钱包入账。
         * 钱包入账由用户确认完成或管理员强制完成触发。
         */
        return toRunnerOrderActionVO(
                updatedOrder,
                "标记送达成功，等待用户确认"
        );
    }

    // =========================================================
    // 跑腿员申请取消
    // =========================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RunnerCancelRequestVO requestCancel(
            Long orderId,
            RunnerCancelOrderDTO cancelDTO) {

        RunnerContext runnerContext =
                getCurrentRunnerContext(false);

        normalizeCancelDTO(cancelDTO);

        CampusOrder order = getExistingOrder(orderId);

        String idempotentKey =
                buildIdempotentKey(
                        CANCEL_REQUEST_KEY_PREFIX,
                        runnerContext.userId(),
                        orderId,
                        cancelDTO.getRequestId()
                );

        String requestHash =
                buildRequestHash(
                        Map.of(
                                "operationType",
                                "RUNNER_CANCEL_REQUEST",
                                "runnerId",
                                runnerContext.userId(),
                                "orderId",
                                orderId,
                                "cancelReasonType",
                                cancelDTO.getCancelReasonType(),
                                "cancelReason",
                                cancelDTO.getCancelReason()
                        )
                );

        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .RUNNER_ORDER_OPERATION
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                runnerContext.userId(),
                RunnerCancelRequestVO.class,
                () -> doRequestCancel(
                        order,
                        runnerContext.userId(),
                        cancelDTO
                )
        );
    }

    private RunnerCancelRequestVO doRequestCancel(
            CampusOrder order,
            Long runnerId,
            RunnerCancelOrderDTO cancelDTO) {

        checkRunnerOwnsOrder(order, runnerId);

        OrderCancelRequest existingPending =
                findPendingRunnerCancelRequest(
                        order.getId(),
                        runnerId
                );

        if (OrderStatusEnum.PLATFORM_PROCESSING
                .getCode()
                .equals(order.getOrderStatus())) {

            if (existingPending != null) {
                return toRunnerCancelRequestVO(
                        order,
                        existingPending
                );
            }

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单已进入平台处理流程"
            );
        }

        boolean canRequestCancel =
                OrderStatusEnum.ACCEPTED
                        .getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.PICKED_UP
                        .getCode()
                        .equals(order.getOrderStatus())
                        || OrderStatusEnum.DELIVERING
                        .getCode()
                        .equals(order.getOrderStatus());

        if (!canRequestCancel) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前订单状态不允许申请取消"
            );
        }

        if (existingPending != null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "当前订单已有待处理取消申请"
            );
        }

        Integer fromStatus = order.getOrderStatus();
        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now = LocalDateTime.now();

        LambdaUpdateWrapper<CampusOrder> wrapper =
                new LambdaUpdateWrapper<>();

        wrapper.eq(
                CampusOrder::getId,
                order.getId()
        );
        wrapper.eq(
                CampusOrder::getRunnerId,
                runnerId
        );
        wrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );
        wrapper.eq(
                CampusOrder::getOrderStatus,
                fromStatus
        );

        wrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode()
        );
        wrapper.set(
                CampusOrder::getUpdateTime,
                now
        );
        wrapper.set(
                CampusOrder::getUpdateUser,
                runnerId
        );
        wrapper.setSql("version = version + 1");

        int orderRows =
                campusOrderMapper.update(
                        null,
                        wrapper
                );

        if (orderRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单状态已发生变化，无法申请取消"
            );
        }

        OrderCancelRequest cancelRequest =
                new OrderCancelRequest();

        cancelRequest.setSchoolId(order.getSchoolId());
        cancelRequest.setCampusId(order.getCampusId());

        cancelRequest.setCancelNo(
                OrderNoGenerator.cancelNo()
        );

        cancelRequest.setOrderId(order.getId());
        cancelRequest.setOrderNo(order.getOrderNo());

        cancelRequest.setRequesterType(
                OrderOperatorTypeEnum.RUNNER.getCode()
        );
        cancelRequest.setRequesterId(runnerId);

        cancelRequest.setCancelReasonType(
                cancelDTO.getCancelReasonType()
        );
        cancelRequest.setCancelReason(
                cancelDTO.getCancelReason()
        );

        cancelRequest.setCancelStatus(
                CancelRequestStatusEnum.PENDING.getCode()
        );

        cancelRequest.setHandleUser(null);
        cancelRequest.setHandleTime(null);
        cancelRequest.setHandleResult(null);

        cancelRequest.setCreateTime(now);
        cancelRequest.setUpdateTime(now);

        cancelRequest.setCreateUser(runnerId);
        cancelRequest.setUpdateUser(runnerId);
        cancelRequest.setDeleted(0L);

        int cancelRows =
                orderCancelRequestMapper.insert(
                        cancelRequest
                );

        if (cancelRows != 1
                || cancelRequest.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "取消申请保存失败"
            );
        }

        CampusOrder updatedOrder =
                getExistingOrder(order.getId());

        /*
         * 当前数据库 event_type 只有 1~11，
         * 没有独立“申请取消”事件码。
         *
         * 使用 CANCEL 事件，通过 operationDesc 区分：
         * 这里只是申请取消，不代表已经取消。
         */
        saveStatusLog(
                updatedOrder,
                fromStatus,
                OrderStatusEnum.PLATFORM_PROCESSING.getCode(),
                OrderEventTypeEnum.CANCEL.getCode(),
                OrderOperatorTypeEnum.RUNNER.getCode(),
                runnerId,
                "跑腿员申请取消订单",
                cancelDTO.getCancelReason()
        );

        return toRunnerCancelRequestVO(
                updatedOrder,
                cancelRequest
        );
    }

    // =========================================================
    // 公共校验
    // =========================================================

    private RunnerContext getCurrentRunnerContext(
            boolean requireCanAccept) {

        Object loginId = StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED,
                    "未登录或登录已失效"
            );
        }

        Long userId =
                Long.valueOf(loginId.toString());

        SysUser user =
                sysUserMapper.selectById(userId);

        if (user == null || isDeleted(user.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "用户不存在"
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "用户账号已禁用"
            );
        }

        LambdaQueryWrapper<RunnerProfile> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                RunnerProfile::getUserId,
                userId
        );
        wrapper.last("LIMIT 1");

        if (!RunnerStatusEnum.CERTIFIED
                .getCode()
                .equals(user.getRunnerStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "当前用户尚未通过跑腿员认证"
            );
        }
        RunnerProfile profile =
                runnerProfileMapper.selectOne(wrapper);

        if (profile == null
                || isDeleted(profile.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "当前用户尚未认证为跑腿员"
            );
        }

        if (!RUNNER_STATUS_NORMAL.equals(
                profile.getRunnerStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "跑腿员账号当前不可用"
            );
        }

        if (requireCanAccept
                && !CAN_ACCEPT_ORDER.equals(
                profile.getCanAcceptOrder())) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "当前跑腿员不允许接单"
            );
        }

        return new RunnerContext(
                userId,
                user,
                profile
        );
    }

    private CampusOrder getExistingOrder(Long orderId) {
        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(orderId);

        if (order == null
                || isDeleted(order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private void checkRunnerOwnsOrder(
            CampusOrder order,
            Long runnerId) {

        if (!Objects.equals(
                order.getRunnerId(),
                runnerId)) {

            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权操作该订单"
            );
        }
    }

    private Integer requireOrderVersion(
            CampusOrder order) {

        if (order.getVersion() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单版本号不能为空"
            );
        }

        return order.getVersion();
    }

    // =========================================================
    // 凭证
    // =========================================================

    private List<Long> validateProofFiles(
            List<Long> fileIds,
            Long runnerId,
            Integer expectedBizType) {

        if (fileIds == null || fileIds.isEmpty()) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "至少上传一张凭证"
            );
        }

        List<Long> distinctIds =
                new ArrayList<>(
                        new LinkedHashSet<>(fileIds)
                );

        if (distinctIds.size() > 9) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "凭证数量不能超过9个"
            );
        }

        List<FileResource> files =
                fileResourceMapper.selectBatchIds(
                        distinctIds
                );

        if (files == null
                || files.size() != distinctIds.size()) {

            throw new BusinessException(
                    ErrorCodeEnum.DATA_NOT_FOUND,
                    "部分凭证文件不存在"
            );
        }

        for (FileResource file : files) {
            if (file == null
                    || isDeleted(file.getDeleted())) {

                throw new BusinessException(
                        ErrorCodeEnum.DATA_NOT_FOUND,
                        "凭证文件不存在"
                );
            }

            if (!Objects.equals(
                    file.getUploaderId(),
                    runnerId)
                    || !APP_FILE_UPLOADER_TYPE.equals(
                    file.getUploaderType())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "只能使用自己上传的凭证文件"
                );
            }

            if (!Objects.equals(
                    file.getBizType(),
                    expectedBizType)) {

                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "凭证文件业务类型不匹配"
                );
            }
        }

        return distinctIds;
    }

    private void saveOrderProofs(
            CampusOrder order,
            List<Long> fileIds,
            Integer proofType,
            Long runnerId,
            String remark,
            LocalDateTime now) {

        for (Long fileId : fileIds) {
            OrderProof proof = new OrderProof();

            proof.setOrderId(order.getId());
            proof.setOrderNo(order.getOrderNo());
            proof.setProofType(proofType);
            proof.setFileId(fileId);

            proof.setUploaderId(runnerId);
            proof.setUploaderType(
                    OrderOperatorTypeEnum.RUNNER.getCode()
            );

            proof.setProofRemark(remark);

            proof.setCreateTime(now);
            proof.setUpdateTime(now);

            proof.setCreateUser(runnerId);
            proof.setUpdateUser(runnerId);
            proof.setDeleted(0L);

            int rows =
                    orderProofMapper.insert(proof);

            if (rows != 1
                    || proof.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "订单凭证保存失败"
                );
            }
        }
    }

    // =========================================================
    // 取消申请查询
    // =========================================================

    private OrderCancelRequest
    findPendingRunnerCancelRequest(
            Long orderId,
            Long runnerId) {

        LambdaQueryWrapper<OrderCancelRequest> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderCancelRequest::getOrderId,
                orderId
        );
        wrapper.eq(
                OrderCancelRequest::getRequesterType,
                OrderOperatorTypeEnum.RUNNER.getCode()
        );
        wrapper.eq(
                OrderCancelRequest::getRequesterId,
                runnerId
        );
        wrapper.eq(
                OrderCancelRequest::getCancelStatus,
                CancelRequestStatusEnum.PENDING.getCode()
        );

        wrapper.orderByDesc(
                OrderCancelRequest::getId
        );
        wrapper.last("LIMIT 1");

        return orderCancelRequestMapper.selectOne(
                wrapper
        );
    }

    // =========================================================
    // 状态日志
    // =========================================================

    private void saveStatusLog(
            CampusOrder order,
            Integer fromStatus,
            Integer toStatus,
            Integer eventType,
            Integer operatorType,
            Long operatorId,
            String operationDesc,
            String reason) {

        OrderStatusLog log =
                new OrderStatusLog();

        log.setSchoolId(order.getSchoolId());
        log.setCampusId(order.getCampusId());

        log.setOrderId(order.getId());
        log.setOrderNo(order.getOrderNo());

        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);

        log.setEventType(eventType);
        log.setOperatorType(operatorType);
        log.setOperatorId(
                operatorId == null ? 0L : operatorId
        );

        log.setOperationDesc(operationDesc);
        log.setReason(reason);

        log.setCreateUser(
                operatorId == null ? 0L : operatorId
        );
        log.setUpdateUser(
                operatorId == null ? 0L : operatorId
        );
        log.setDeleted(0L);

        int rows =
                orderStatusLogMapper.insert(log);

        if (rows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单状态日志保存失败"
            );
        }
    }

    // =========================================================
    // 参数规范化
    // =========================================================

    private void normalizeHallPageQuery(
            RunnerOrderHallPageQueryDTO queryDTO) {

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

    private void normalizeRunnerPageQuery(
            RunnerOrderPageQueryDTO queryDTO) {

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

    private void normalizeProofDTO(
            RunnerOrderProofDTO proofDTO) {

        proofDTO.setRequestId(
                normalizeRequestId(
                        proofDTO.getRequestId()
                )
        );

        proofDTO.setProofRemark(
                trimToNull(
                        proofDTO.getProofRemark()
                )
        );

        if (proofDTO.getProofFileIds() == null
                || proofDTO.getProofFileIds().isEmpty()) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "至少上传一张凭证"
            );
        }
    }

    private void normalizeCancelDTO(
            RunnerCancelOrderDTO cancelDTO) {

        cancelDTO.setRequestId(
                normalizeRequestId(
                        cancelDTO.getRequestId()
                )
        );

        if (cancelDTO.getCancelReasonType() == null
                || cancelDTO.getCancelReasonType() < 0
                || cancelDTO.getCancelReasonType() > 5) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因类型不合法"
            );
        }

        cancelDTO.setCancelReason(
                trimToNull(
                        cancelDTO.getCancelReason()
                )
        );

        if (!StringUtils.hasText(
                cancelDTO.getCancelReason())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "取消原因不能为空"
            );
        }
    }

    private String normalizeRequestId(
            String requestId) {

        String value = trimToNull(requestId);

        if (!StringUtils.hasText(value)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (value.length() < 8
                || value.length() > 64) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8至64位之间"
            );
        }

        return value;
    }

    // =========================================================
    // 幂等键和请求摘要
    // =========================================================

    private String buildIdempotentKey(
            String prefix,
            Long runnerId,
            Long orderId,
            String requestId) {

        String key =
                prefix
                        + runnerId
                        + ":"
                        + orderId
                        + ":"
                        + requestId;

        if (key.length() > 128) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "幂等键长度超过128位"
            );
        }

        return key;
    }

    private String buildRequestHash(
            Map<String, Object> requestParams) {

        try {
            String canonicalJson =
                    objectMapper.writeValueAsString(
                            new TreeMap<>(
                                    requestParams
                            )
                    );

            MessageDigest digest =
                    MessageDigest.getInstance(
                            "SHA-256"
                    );

            byte[] hashBytes =
                    digest.digest(
                            canonicalJson.getBytes(
                                    StandardCharsets.UTF_8
                            )
                    );

            return HexFormat
                    .of()
                    .formatHex(hashBytes);

        } catch (JsonProcessingException
                 | NoSuchAlgorithmException exception) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "请求摘要生成失败"
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private RunnerOrderHallVO toRunnerOrderHallVO(
            CampusOrder order) {

        return RunnerOrderHallVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .categoryId(order.getCategoryId())
                .categoryCode(order.getCategoryCode())
                .categoryName(order.getCategoryName())
                .pickupLocationId(
                        order.getPickupLocationId()
                )
                .pickupLocationName(
                        order.getPickupLocationName()
                )
                .deliveryLocationId(
                        order.getDeliveryLocationId()
                )
                .deliveryLocationName(
                        order.getDeliveryLocationName()
                )
                .orderAmount(order.getOrderAmount())
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .expectDeliveryTime(
                        order.getExpectDeliveryTime()
                )
                .createTime(order.getCreateTime())
                .payTime(order.getPayTime())
                .build();
    }

    private RunnerOrderPageVO toRunnerOrderPageVO(
            CampusOrder order) {

        return RunnerOrderPageVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .userId(order.getUserId())
                .runnerId(order.getRunnerId())
                .categoryId(order.getCategoryId())
                .categoryCode(order.getCategoryCode())
                .categoryName(order.getCategoryName())
                .pickupLocationName(
                        order.getPickupLocationName()
                )
                .pickupAddressDetail(
                        order.getPickupAddressDetail()
                )
                .pickupCodeMasked(
                        maskPickupCodeForView(
                                order.getPickupCodeCipher()
                        )
                )
                .deliveryLocationName(
                        order.getDeliveryLocationName()
                )
                .deliveryAddressDetail(
                        order.getDeliveryAddressDetail()
                )
                .contactName(order.getContactName())
                .contactPhone(order.getContactPhone())
                .itemDescription(
                        order.getItemDescription()
                )
                .orderRemark(order.getOrderRemark())
                .orderAmount(order.getOrderAmount())
                .runnerIncomeAmount(
                        order.getRunnerIncomeAmount()
                )
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .expectDeliveryTime(
                        order.getExpectDeliveryTime()
                )
                .createTime(order.getCreateTime())
                .acceptTime(order.getAcceptTime())
                .pickupTime(order.getPickupTime())
                .deliveryStartTime(
                        order.getDeliveryStartTime()
                )
                .deliveredTime(
                        order.getDeliveredTime()
                )
                .completeTime(order.getCompleteTime())
                .build();
    }

    private RunnerOrderActionVO toRunnerOrderActionVO(
            CampusOrder order,
            String actionDesc) {

        return RunnerOrderActionVO.builder()
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .runnerId(order.getRunnerId())
                .orderStatus(order.getOrderStatus())
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .payStatus(order.getPayStatus())
                .payStatusText(
                        payStatusText(
                                order.getPayStatus()
                        )
                )
                .fundStatus(order.getFundStatus())
                .fundStatusText(
                        fundStatusText(
                                order.getFundStatus()
                        )
                )
                .actionTime(LocalDateTime.now())
                .actionDesc(actionDesc)
                .build();
    }

    private RunnerCancelRequestVO
    toRunnerCancelRequestVO(
            CampusOrder order,
            OrderCancelRequest cancelRequest) {

        return RunnerCancelRequestVO.builder()
                .cancelRequestId(
                        cancelRequest.getId()
                )
                .cancelNo(
                        cancelRequest.getCancelNo()
                )
                .orderId(order.getId())
                .orderNo(order.getOrderNo())
                .runnerId(
                        cancelRequest.getRequesterId()
                )
                .cancelStatus(
                        cancelRequest.getCancelStatus()
                )
                .cancelStatusText(
                        cancelStatusText(
                                cancelRequest
                                        .getCancelStatus()
                        )
                )
                .orderStatus(
                        order.getOrderStatus()
                )
                .orderStatusText(
                        orderStatusText(
                                order.getOrderStatus()
                        )
                )
                .createTime(
                        cancelRequest.getCreateTime()
                )
                .build();
    }

    // =========================================================
    // 文本转换
    // =========================================================

    private String orderStatusText(Integer status) {
        if (status == null) {
            return "-";
        }

        for (OrderStatusEnum item
                : OrderStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String payStatusText(Integer status) {
        if (status == null) {
            return "-";
        }

        for (OrderPayStatusEnum item
                : OrderPayStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String fundStatusText(Integer status) {
        if (status == null) {
            return "-";
        }

        for (OrderFundStatusEnum item
                : OrderFundStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String cancelStatusText(Integer status) {
        if (status == null) {
            return "-";
        }

        for (CancelRequestStatusEnum item
                : CancelRequestStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String maskPickupCodeForView(
            String pickupCodeCipher) {

        if (!StringUtils.hasText(
                pickupCodeCipher)) {

            return null;
        }

        String value =
                pickupCodeCipher.trim();

        if (value.length() <= 2) {
            return "**";
        }

        return "***"
                + value.substring(
                value.length() - 2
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
                && !Long.valueOf(0L)
                .equals(deleted);
    }

    private record RunnerContext(
            Long userId,
            SysUser user,
            RunnerProfile profile) {
    }
}
