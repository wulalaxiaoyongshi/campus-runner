package com.campus.runner.modules.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.dto.AppComplaintCreateDTO;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.ComplaintEvidence;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.entity.OrderStatusLog;
import com.campus.runner.modules.order.enums.ComplaintEvidenceTypeEnum;
import com.campus.runner.modules.order.enums.ComplaintStatusEnum;
import com.campus.runner.modules.order.enums.ComplaintTypeEnum;
import com.campus.runner.modules.order.enums.OrderEventTypeEnum;
import com.campus.runner.modules.order.enums.OrderFundStatusEnum;
import com.campus.runner.modules.order.enums.OrderOperatorTypeEnum;
import com.campus.runner.modules.order.enums.OrderPayStatusEnum;
import com.campus.runner.modules.order.enums.OrderStatusEnum;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.ComplaintEvidenceMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import com.campus.runner.modules.order.mapper.OrderStatusLogMapper;
import com.campus.runner.modules.order.service.AppComplaintService;
import com.campus.runner.modules.order.support.OrderNoGenerator;
import com.campus.runner.modules.order.vo.AppComplaintVO;
import com.campus.runner.modules.order.vo.ComplaintEvidenceVO;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * 小程序用户投诉服务实现。
 *
 * 核心保证：
 * 1. 使用 idempotent_record 实现请求幂等；
 * 2. 使用 campus_order.version 防止投诉与确认完成同时成功；
 * 3. 投诉、证据、文件绑定、订单状态和状态日志同事务；
 * 4. 只允许订单用户投诉自己的订单；
 * 5. 只允许待确认、已支付、资金冻结的订单发起投诉。
 */
@Service
@RequiredArgsConstructor
public class AppComplaintServiceImpl
        implements AppComplaintService {

    /**
     * 文件业务类型：投诉证据。
     */
    private static final Integer FILE_BIZ_TYPE_COMPLAINT = 2;

    /**
     * 文件上传人类型：小程序用户。
     */
    private static final Integer FILE_UPLOADER_TYPE_APP_USER = 1;

    /**
     * 文件状态：正常。
     */
    private static final Integer FILE_STATUS_NORMAL = 1;

    /**
     * 文件绑定状态。
     */
    private static final Integer FILE_BIND_STATUS_UNBOUND = 0;
    private static final Integer FILE_BIND_STATUS_BOUND = 1;

    private static final Long NOT_DELETED = 0L;

    /**
     * 投诉幂等键前缀。
     */
    private static final String APP_COMPLAINT_KEY_PREFIX =
            "APP_ORDER:COMPLAINT:";

    /**
     * 请求摘要中的操作标识。
     */
    private static final String APP_COMPLAINT_OPERATION =
            "APP_ORDER_COMPLAINT";

    private static final String APP_FILE_PREVIEW_PREFIX =
            "/app-api/v1/files/";

    private final CampusOrderMapper campusOrderMapper;
    private final OrderComplaintMapper orderComplaintMapper;
    private final ComplaintEvidenceMapper complaintEvidenceMapper;
    private final OrderStatusLogMapper orderStatusLogMapper;
    private final FileResourceMapper fileResourceMapper;
    private final SysUserMapper sysUserMapper;

    private final IdempotentService idempotentService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppComplaintVO createComplaint(
            Long orderId,
            AppComplaintCreateDTO createDTO) {

        /*
         * 1. 获取并校验当前用户。
         */
        Long userId = getCurrentAppUserId();
        getEnabledAppUser(userId);

        /*
         * 2. 规范化和校验请求。
         */
        normalizeCreateDTO(createDTO);
        validateCreateDTO(createDTO);

        /*
         * 3. 查询订单和校验归属。
         */
        CampusOrder order =
                getExistingOrder(orderId);

        checkOrderOwner(
                order,
                userId
        );

        /*
         * 4. 生成投诉请求幂等键。
         *
         * 同一用户、同一订单、同一个 requestId
         * 只会真正执行一次。
         */
        String idempotentKey =
                APP_COMPLAINT_KEY_PREFIX
                        + userId
                        + ":"
                        + order.getId()
                        + ":"
                        + createDTO.getRequestId();

        /*
         * 5. 构建稳定的请求摘要。
         *
         * evidenceFileIds 已经完成：
         * 去重 + 排序。
         */
        Map<String, Object> requestParams =
                new TreeMap<>();

        requestParams.put(
                "operationType",
                APP_COMPLAINT_OPERATION
        );

        requestParams.put(
                "userId",
                userId
        );

        requestParams.put(
                "orderId",
                order.getId()
        );

        requestParams.put(
                "complaintType",
                createDTO.getComplaintType()
        );

        requestParams.put(
                "complaintContent",
                createDTO.getComplaintContent()
        );

        requestParams.put(
                "evidenceFileIds",
                createDTO.getEvidenceFileIds()
        );

        String requestHash =
                buildRequestHash(requestParams);

        /*
         * 6. 在当前事务中执行幂等业务。
         */
        return idempotentService.execute(
                idempotentKey,
                IdempotentBizTypeEnum
                        .CREATE_COMPLAINT
                        .getCode(),
                order.getId(),
                order.getOrderNo(),
                requestHash,
                null,
                userId,
                AppComplaintVO.class,
                () -> doCreateComplaint(
                        order,
                        userId,
                        createDTO
                )
        );
    }

    /**
     * 真正创建投诉。
     */
    private AppComplaintVO doCreateComplaint(
            CampusOrder order,
            Long userId,
            AppComplaintCreateDTO createDTO) {

        /*
         * 1. 防止同一订单已经存在活动投诉。
         *
         * 数据库当前没有活动投诉唯一索引，
         * 这里先做业务检查。
         *
         * 并发请求最终仍由订单 version 和原状态条件兜底。
         */
        OrderComplaint activeComplaint =
                findActiveComplaint(
                        order.getId(),
                        userId
                );

        if (activeComplaint != null) {
            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_ALREADY_EXISTS,
                    "当前订单已有待处理投诉"
            );
        }

        /*
         * 2. 校验订单业务状态。
         *
         * 用户确认完成与投诉都只能从 WAIT_CONFIRM 开始，
         * 并竞争相同的订单 version，因此不能同时成功。
         */
        validateOrderCanComplain(order);

        /*
         * 3. 先校验证据文件。
         *
         * 即使后续任意步骤失败，整个事务也会回滚。
         */
        List<FileResource> evidenceFiles =
                getValidEvidenceFiles(
                        createDTO.getEvidenceFileIds(),
                        userId
                );

        Integer currentVersion =
                requireOrderVersion(order);

        LocalDateTime now =
                LocalDateTime.now();

        /*
         * 4. 使用订单乐观锁抢占状态。
         *
         * 只有仍然满足：
         * WAIT_CONFIRM + PAID + FROZEN + 原 version
         *
         * 才能进入投诉处理中。
         */
        LambdaUpdateWrapper<CampusOrder> orderWrapper =
                new LambdaUpdateWrapper<>();

        orderWrapper.eq(
                CampusOrder::getId,
                order.getId()
        );

        orderWrapper.eq(
                CampusOrder::getUserId,
                userId
        );

        orderWrapper.eq(
                CampusOrder::getRunnerId,
                order.getRunnerId()
        );

        orderWrapper.eq(
                CampusOrder::getVersion,
                currentVersion
        );

        orderWrapper.eq(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.WAIT_CONFIRM.getCode()
        );

        orderWrapper.eq(
                CampusOrder::getPayStatus,
                OrderPayStatusEnum.PAID.getCode()
        );

        orderWrapper.eq(
                CampusOrder::getFundStatus,
                OrderFundStatusEnum.FROZEN.getCode()
        );

        orderWrapper.set(
                CampusOrder::getOrderStatus,
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode()
        );

        orderWrapper.set(
                CampusOrder::getUpdateTime,
                now
        );

        orderWrapper.set(
                CampusOrder::getUpdateUser,
                userId
        );

        orderWrapper.setSql(
                "version = version + 1"
        );

        int orderRows =
                campusOrderMapper.update(
                        null,
                        orderWrapper
                );

        if (orderRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单状态已发生变化，无法发起投诉"
            );
        }

        /*
         * 5. 创建投诉主记录。
         */
        OrderComplaint complaint =
                new OrderComplaint();

        complaint.setSchoolId(
                order.getSchoolId()
        );

        complaint.setCampusId(
                order.getCampusId()
        );

        complaint.setComplaintNo(
                OrderNoGenerator.complaintNo()
        );

        complaint.setOrderId(
                order.getId()
        );

        complaint.setOrderNo(
                order.getOrderNo()
        );

        complaint.setUserId(userId);

        complaint.setRunnerId(
                order.getRunnerId()
        );

        complaint.setComplaintType(
                createDTO.getComplaintType()
        );

        complaint.setComplaintContent(
                createDTO.getComplaintContent()
        );

        complaint.setComplaintStatus(
                ComplaintStatusEnum.PENDING.getCode()
        );

        complaint.setHandleUser(null);
        complaint.setHandleTime(null);
        complaint.setHandleResult(null);

        complaint.setRefundAmount(
                zeroMoney()
        );

        complaint.setPenaltyAmount(
                zeroMoney()
        );

        complaint.setCreateTime(now);
        complaint.setUpdateTime(now);

        complaint.setCreateUser(userId);
        complaint.setUpdateUser(userId);

        complaint.setDeleted(NOT_DELETED);

        try {
            int complaintRows =
                    orderComplaintMapper.insert(
                            complaint
                    );

            if (complaintRows != 1
                    || complaint.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "投诉记录保存失败"
                );
            }
        } catch (DuplicateKeyException exception) {
            /*
             * 当前主要可能是 complaint_no 极低概率碰撞。
             *
             * 事务会回滚订单状态更新。
             */
            throw new BusinessException(
                    ErrorCodeEnum.DATA_EXISTS,
                    "投诉记录已存在，请重新提交"
            );
        }

        /*
         * 6. 保存证据关联并原子绑定文件。
         */
        List<ComplaintEvidence> evidences =
                saveComplaintEvidences(
                        complaint,
                        order,
                        evidenceFiles,
                        userId,
                        now
                );

        /*
         * 7. 查询更新后的订单。
         */
        CampusOrder updatedOrder =
                getExistingOrder(
                        order.getId()
                );

        /*
         * 8. 写订单状态日志。
         *
         * 日志 reason 字段只有 varchar(255)，
         * 因此不能直接写入最多 1000 字的完整投诉内容。
         */
        saveStatusLog(
                updatedOrder,
                OrderStatusEnum.WAIT_CONFIRM.getCode(),
                OrderStatusEnum.COMPLAINT_PROCESSING.getCode(),
                OrderEventTypeEnum.COMPLAINT.getCode(),
                OrderOperatorTypeEnum.USER.getCode(),
                userId,
                "用户发起订单投诉，投诉单号："
                        + complaint.getComplaintNo(),
                truncate(
                        createDTO.getComplaintContent(),
                        255
                )
        );

        return toAppComplaintVO(
                complaint,
                updatedOrder,
                evidences
        );
    }

    // =========================================================
    // 订单校验
    // =========================================================

    private void validateOrderCanComplain(
            CampusOrder order) {

        if (order.getRunnerId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单尚未分配跑腿员，无法投诉"
            );
        }

        if (!OrderStatusEnum.WAIT_CONFIRM
                .getCode()
                .equals(order.getOrderStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "只有待确认订单可以发起投诉"
            );
        }

        if (!OrderPayStatusEnum.PAID
                .getCode()
                .equals(order.getPayStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单未支付，无法发起投诉"
            );
        }

        if (!OrderFundStatusEnum.FROZEN
                .getCode()
                .equals(order.getFundStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单资金状态异常，无法发起投诉"
            );
        }

        if (order.getDeliveredTime() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_STATUS_NOT_ALLOWED,
                    "订单尚未标记送达，无法发起投诉"
            );
        }
    }

    private OrderComplaint findActiveComplaint(
            Long orderId,
            Long userId) {

        LambdaQueryWrapper<OrderComplaint> wrapper =
                new LambdaQueryWrapper<>();

        wrapper.eq(
                OrderComplaint::getOrderId,
                orderId
        );

        wrapper.eq(
                OrderComplaint::getUserId,
                userId
        );

        wrapper.in(
                OrderComplaint::getComplaintStatus,
                ComplaintStatusEnum.PENDING.getCode(),
                ComplaintStatusEnum.PROCESSING.getCode()
        );

        wrapper.orderByDesc(
                OrderComplaint::getId
        );

        wrapper.last("LIMIT 1");

        return orderComplaintMapper.selectOne(
                wrapper
        );
    }

    private CampusOrder getExistingOrder(
            Long orderId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "订单ID不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectById(
                        orderId
                );

        if (order == null
                || isDeleted(order.getDeleted())) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND,
                    "订单不存在"
            );
        }

        return order;
    }

    private void checkOrderOwner(
            CampusOrder order,
            Long userId) {

        if (!Objects.equals(
                order.getUserId(),
                userId)) {

            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_BELONG_TO_USER,
                    "订单不属于当前用户"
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
    // 投诉证据
    // =========================================================

    /**
     * 校验投诉证据文件。
     *
     * 规则：
     * 1. 文件必须存在且未删除；
     * 2. bizType 必须是投诉证据；
     * 3. 必须由当前小程序用户上传；
     * 4. 文件状态必须正常；
     * 5. 文件必须尚未绑定；
     * 6. 临时文件不能已经过期。
     */
    private List<FileResource> getValidEvidenceFiles(
            List<Long> evidenceFileIds,
            Long userId) {

        if (evidenceFileIds == null
                || evidenceFileIds.isEmpty()) {

            return Collections.emptyList();
        }

        List<Long> distinctIds =
                evidenceFileIds.stream()
                        .filter(Objects::nonNull)
                        .distinct()
                        .sorted()
                        .toList();

        if (distinctIds.isEmpty()) {
            return Collections.emptyList();
        }

        if (distinctIds.size() > 9) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉证据数量不能超过9个"
            );
        }

        List<FileResource> files =
                fileResourceMapper.selectBatchIds(
                        distinctIds
                );

        if (files == null
                || files.size() != distinctIds.size()) {

            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                    "部分投诉证据文件不存在"
            );
        }

        LocalDateTime now =
                LocalDateTime.now();

        for (FileResource file : files) {
            if (file == null
                    || isDeleted(file.getDeleted())) {

                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件不存在"
                );
            }

            if (!FILE_BIZ_TYPE_COMPLAINT.equals(
                    file.getBizType())) {

                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "文件业务类型不是投诉证据"
                );
            }

            if (!Objects.equals(
                    file.getUploaderId(),
                    userId)
                    || !FILE_UPLOADER_TYPE_APP_USER.equals(
                    file.getUploaderType())) {

                throw new BusinessException(
                        ErrorCodeEnum.FORBIDDEN,
                        "只能使用自己上传的投诉证据"
                );
            }

            if (!FILE_STATUS_NORMAL.equals(
                    file.getFileStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件已禁用"
                );
            }

            if (!FILE_BIND_STATUS_UNBOUND.equals(
                    file.getBindStatus())) {

                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件已被其他业务绑定"
                );
            }

            if (file.getExpireTime() != null
                    && !file.getExpireTime()
                    .isAfter(now)) {

                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件已过期"
                );
            }
        }

        /*
         * 按请求中规范化后的 ID 顺序返回，
         * 避免 selectBatchIds 返回顺序不稳定。
         */
        Map<Long, FileResource> fileMap =
                new TreeMap<>();

        for (FileResource file : files) {
            fileMap.put(
                    file.getId(),
                    file
            );
        }

        List<FileResource> result =
                new ArrayList<>(
                        distinctIds.size()
                );

        for (Long fileId : distinctIds) {
            FileResource file =
                    fileMap.get(fileId);

            if (file == null) {
                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件数据异常"
                );
            }

            result.add(file);
        }

        return result;
    }

    /**
     * 保存投诉证据，并将文件从未绑定改为已绑定。
     */
    private List<ComplaintEvidence> saveComplaintEvidences(
            OrderComplaint complaint,
            CampusOrder order,
            List<FileResource> files,
            Long userId,
            LocalDateTime now) {

        if (files == null || files.isEmpty()) {
            return Collections.emptyList();
        }

        List<ComplaintEvidence> evidences =
                new ArrayList<>(
                        files.size()
                );

        for (FileResource file : files) {
            /*
             * 先原子绑定文件。
             *
             * where 中包含 bind_status=0，
             * 可以防止同一个文件被并发绑定到两个业务。
             */
            LambdaUpdateWrapper<FileResource> fileWrapper =
                    new LambdaUpdateWrapper<>();

            fileWrapper.eq(
                    FileResource::getId,
                    file.getId()
            );

            fileWrapper.eq(
                    FileResource::getUploaderId,
                    userId
            );

            fileWrapper.eq(
                    FileResource::getUploaderType,
                    FILE_UPLOADER_TYPE_APP_USER
            );

            fileWrapper.eq(
                    FileResource::getBizType,
                    FILE_BIZ_TYPE_COMPLAINT
            );

            fileWrapper.eq(
                    FileResource::getFileStatus,
                    FILE_STATUS_NORMAL
            );

            fileWrapper.eq(
                    FileResource::getBindStatus,
                    FILE_BIND_STATUS_UNBOUND
            );

            fileWrapper.set(
                    FileResource::getBindStatus,
                    FILE_BIND_STATUS_BOUND
            );

            fileWrapper.set(
                    FileResource::getUpdateTime,
                    now
            );

            fileWrapper.set(
                    FileResource::getUpdateUser,
                    userId
            );

            int fileRows =
                    fileResourceMapper.update(
                            null,
                            fileWrapper
                    );

            if (fileRows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.COMPLAINT_EVIDENCE_INVALID,
                        "投诉证据文件状态已发生变化"
                );
            }

            ComplaintEvidence evidence =
                    new ComplaintEvidence();

            evidence.setComplaintId(
                    complaint.getId()
            );

            evidence.setComplaintNo(
                    complaint.getComplaintNo()
            );

            evidence.setOrderId(
                    order.getId()
            );

            evidence.setOrderNo(
                    order.getOrderNo()
            );

            evidence.setFileId(
                    file.getId()
            );

            evidence.setEvidenceType(
                    resolveEvidenceType(file)
            );

            evidence.setUploaderId(userId);

            evidence.setUploaderType(
                    OrderOperatorTypeEnum.USER.getCode()
            );

            evidence.setEvidenceRemark(
                    buildEvidenceRemark(file)
            );

            evidence.setCreateTime(now);
            evidence.setUpdateTime(now);

            evidence.setCreateUser(userId);
            evidence.setUpdateUser(userId);

            evidence.setDeleted(NOT_DELETED);

            int evidenceRows =
                    complaintEvidenceMapper.insert(
                            evidence
                    );

            if (evidenceRows != 1
                    || evidence.getId() == null) {

                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "投诉证据关联保存失败"
                );
            }

            evidences.add(evidence);
        }

        return evidences;
    }

    /**
     * 根据文件 MIME 类型设置证据类型。
     *
     * 当前接口只提交 fileId，无法让前端单独指定证据类型。
     */
    private Integer resolveEvidenceType(
            FileResource file) {

        String mimeType =
                trimToNull(file.getMimeType());

        if (mimeType != null
                && mimeType.toLowerCase()
                .startsWith("image/")) {

            return ComplaintEvidenceTypeEnum
                    .IMAGE
                    .getCode();
        }

        return ComplaintEvidenceTypeEnum
                .OTHER
                .getCode();
    }

    private String buildEvidenceRemark(
            FileResource file) {

        String originalName =
                trimToNull(
                        file.getOriginalName()
                );

        if (originalName == null) {
            return "用户上传的投诉证据";
        }

        return truncate(
                "原始文件名：" + originalName,
                255
        );
    }

    // =========================================================
    // 请求参数处理
    // =========================================================

    private void normalizeCreateDTO(
            AppComplaintCreateDTO createDTO) {

        createDTO.setRequestId(
                trimToNull(
                        createDTO.getRequestId()
                )
        );

        createDTO.setComplaintContent(
                trimToNull(
                        createDTO.getComplaintContent()
                )
        );

        List<Long> fileIds =
                createDTO.getEvidenceFileIds();

        if (fileIds == null
                || fileIds.isEmpty()) {

            createDTO.setEvidenceFileIds(
                    Collections.emptyList()
            );

            return;
        }

        /*
         * 对证据 ID 去重和排序，
         * 保证 requestHash 稳定。
         */
        List<Long> normalizedIds =
                new ArrayList<>(
                        new LinkedHashSet<>(
                                fileIds
                        )
                );

        normalizedIds.sort(
                Long::compareTo
        );

        createDTO.setEvidenceFileIds(
                normalizedIds
        );
    }

    private void validateCreateDTO(
            AppComplaintCreateDTO createDTO) {

        validateRequestId(
                createDTO.getRequestId()
        );

        if (!ComplaintTypeEnum.isValid(
                createDTO.getComplaintType())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉类型不合法"
            );
        }

        if (!StringUtils.hasText(
                createDTO.getComplaintContent())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉内容不能为空"
            );
        }

        int contentLength =
                createDTO
                        .getComplaintContent()
                        .length();

        if (contentLength < 5
                || contentLength > 1000) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉内容长度必须在5至1000位之间"
            );
        }

        List<Long> fileIds =
                createDTO.getEvidenceFileIds();

        if (fileIds != null
                && fileIds.size() > 9) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉证据数量不能超过9个"
            );
        }

        if (fileIds != null) {
            for (Long fileId : fileIds) {
                if (fileId == null
                        || fileId <= 0) {

                    throw new BusinessException(
                            ErrorCodeEnum.PARAM_ERROR,
                            "投诉证据文件ID不合法"
                    );
                }
            }
        }
    }

    private void validateRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        if (requestId.length() < 8
                || requestId.length() > 64) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8至64位之间"
            );
        }
    }

    // =========================================================
    // 用户
    // =========================================================

    private Long getCurrentAppUserId() {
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
                sysUserMapper.selectById(
                        userId
                );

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

        log.setSchoolId(
                order.getSchoolId()
        );

        log.setCampusId(
                order.getCampusId()
        );

        log.setOrderId(
                order.getId()
        );

        log.setOrderNo(
                order.getOrderNo()
        );

        log.setFromStatus(
                fromStatus
        );

        log.setToStatus(
                toStatus
        );

        log.setEventType(
                eventType
        );

        log.setOperatorType(
                operatorType
        );

        log.setOperatorId(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setOperationDesc(
                truncate(operationDesc, 255)
        );

        log.setReason(
                truncate(reason, 255)
        );

        log.setCreateTime(
                LocalDateTime.now()
        );

        log.setUpdateTime(
                LocalDateTime.now()
        );

        log.setCreateUser(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setUpdateUser(
                operatorId == null
                        ? 0L
                        : operatorId
        );

        log.setDeleted(NOT_DELETED);

        int rows =
                orderStatusLogMapper.insert(
                        log
                );

        if (rows != 1
                || log.getId() == null) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "订单状态日志保存失败"
            );
        }
    }

    // =========================================================
    // VO 转换
    // =========================================================

    private AppComplaintVO toAppComplaintVO(
            OrderComplaint complaint,
            CampusOrder order,
            List<ComplaintEvidence> evidences) {

        List<ComplaintEvidenceVO> evidenceVOs =
                evidences == null
                        ? Collections.emptyList()
                        : evidences.stream()
                        .map(this::toComplaintEvidenceVO)
                        .toList();

        return AppComplaintVO.builder()
                .complaintId(
                        complaint.getId()
                )
                .complaintNo(
                        complaint.getComplaintNo()
                )
                .orderId(
                        complaint.getOrderId()
                )
                .orderNo(
                        complaint.getOrderNo()
                )
                .userId(
                        complaint.getUserId()
                )
                .runnerId(
                        complaint.getRunnerId()
                )
                .complaintType(
                        complaint.getComplaintType()
                )
                .complaintTypeText(
                        complaintTypeText(
                                complaint.getComplaintType()
                        )
                )
                .complaintContent(
                        complaint.getComplaintContent()
                )
                .complaintStatus(
                        complaint.getComplaintStatus()
                )
                .complaintStatusText(
                        complaintStatusText(
                                complaint.getComplaintStatus()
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
                .refundAmount(
                        complaint.getRefundAmount()
                )
                .createTime(
                        complaint.getCreateTime()
                )
                .evidences(
                        evidenceVOs
                )
                .build();
    }

    private ComplaintEvidenceVO toComplaintEvidenceVO(
            ComplaintEvidence evidence) {

        return ComplaintEvidenceVO.builder()
                .evidenceId(
                        evidence.getId()
                )
                .fileId(
                        evidence.getFileId()
                )
                .evidenceType(
                        evidence.getEvidenceType()
                )
                .evidenceTypeText(
                        evidenceTypeText(
                                evidence.getEvidenceType()
                        )
                )
                .uploaderId(
                        evidence.getUploaderId()
                )
                .uploaderType(
                        evidence.getUploaderType()
                )
                .evidenceRemark(
                        evidence.getEvidenceRemark()
                )
                .previewUrl(
                        APP_FILE_PREVIEW_PREFIX
                                + evidence.getFileId()
                                + "/preview"
                )
                .createTime(
                        evidence.getCreateTime()
                )
                .build();
    }

    // =========================================================
    // 枚举文本
    // =========================================================

    private String complaintTypeText(
            Integer type) {

        if (type == null) {
            return "-";
        }

        for (ComplaintTypeEnum item
                : ComplaintTypeEnum.values()) {

            if (item.getCode().equals(type)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String complaintStatusText(
            Integer status) {

        if (status == null) {
            return "-";
        }

        for (ComplaintStatusEnum item
                : ComplaintStatusEnum.values()) {

            if (item.getCode().equals(status)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String evidenceTypeText(
            Integer type) {

        if (type == null) {
            return "-";
        }

        for (ComplaintEvidenceTypeEnum item
                : ComplaintEvidenceTypeEnum.values()) {

            if (item.getCode().equals(type)) {
                return item.getDesc();
            }
        }

        return "-";
    }

    private String orderStatusText(
            Integer status) {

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

    // =========================================================
    // 请求摘要与通用工具
    // =========================================================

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
                    "投诉请求摘要生成失败"
            );
        }
    }

    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(
                2,
                RoundingMode.HALF_UP
        );
    }

    private String trimToNull(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String truncate(
            String value,
            int maxLength) {

        String normalized =
                trimToNull(value);

        if (normalized == null) {
            return null;
        }

        if (normalized.length() <= maxLength) {
            return normalized;
        }

        return normalized.substring(
                0,
                maxLength
        );
    }

    private boolean isDeleted(
            Long deleted) {

        return deleted != null
                && !NOT_DELETED.equals(deleted);
    }
}