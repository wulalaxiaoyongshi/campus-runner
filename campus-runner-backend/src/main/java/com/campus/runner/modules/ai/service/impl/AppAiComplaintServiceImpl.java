package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.dto.AiComplaintDraftAnalyzeRequest;
import com.campus.runner.modules.ai.enums.AiComplaintAnalysisSceneEnum;
import com.campus.runner.modules.ai.service.AppAiComplaintService;
import com.campus.runner.modules.ai.support.AiComplaintAnalysisContext;
import com.campus.runner.modules.ai.support.AiComplaintAnalysisCoordinator;
import com.campus.runner.modules.ai.support.AiComplaintContentSafetyService;
import com.campus.runner.modules.ai.support.AiComplaintFactAssembler;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.enums.FileAccessLevelEnum;
import com.campus.runner.modules.file.enums.FileBindStatusEnum;
import com.campus.runner.modules.file.enums.FileStatusEnum;
import com.campus.runner.modules.file.enums.FileUploaderTypeEnum;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.user.entity.SysUser;
import com.campus.runner.modules.user.enums.UserStatusEnum;
import com.campus.runner.modules.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序投诉草稿 AI 分析服务。
 *
 * 安全原则：
 * 1. 必须校验当前用户状态。
 * 2. 必须在 SQL 中校验订单归属。
 * 3. 投诉证据必须属于当前用户。
 * 4. 投诉证据必须是未绑定、未过期的私有投诉证据。
 * 5. 原始投诉正文不能直接写入幂等请求摘要。
 * 6. 传给模型之前必须完成内容安全检查和脱敏。
 */
@Service
@RequiredArgsConstructor
public class AppAiComplaintServiceImpl
        implements AppAiComplaintService {

    /**
     * file_resource.biz_type：
     * 2 表示投诉证据。
     */
    private static final Integer COMPLAINT_EVIDENCE_BIZ_TYPE = 2;

    private static final Long NOT_DELETED = 0L;

    private static final int MAX_EVIDENCE_COUNT = 9;

    private final CampusOrderMapper campusOrderMapper;

    private final FileResourceMapper fileResourceMapper;

    private final SysUserMapper sysUserMapper;

    private final AiComplaintContentSafetyService contentSafetyService;

    private final AiComplaintFactAssembler factAssembler;

    private final AiComplaintAnalysisCoordinator coordinator;

    @Override
    public AiComplaintAnalysisVO analyzeDraft(
            AiComplaintDraftAnalyzeRequest request) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        SysUser currentUser = getCurrentEnabledUser();

        String requestId =normalizeRequestId(request.getRequestId());

        String complaintText = normalizeComplaintText(request.getComplaintText());

        /*
         * 在调用数据库和模型前做输入安全检查。
         */
        contentSafetyService.validate(
                complaintText
        );

        CampusOrder order =
                getOwnedOrder(
                        request.getOrderId(),
                        currentUser.getId()
                );

        List<Long> evidenceIds =
                validateEvidenceFiles(
                        request.getEvidenceFileIds(),
                        currentUser.getId()
                );

        /*
         * requestHash 中不存储原始投诉正文，
         * 只存 SHA-256 摘要，减少敏感信息泄露风险。
         */
        Map<String, Object> requestHashFields =
                new LinkedHashMap<>();

        requestHashFields.put(
                "operation",
                AiComplaintAnalysisSceneEnum.DRAFT.getCode()
        );
        requestHashFields.put(
                "requestId",
                requestId
        );
        requestHashFields.put(
                "orderId",
                order.getId()
        );
        requestHashFields.put(
                "complaintTextHash",
                sha256(complaintText)
        );
        requestHashFields.put(
                "evidenceFileIds",
                evidenceIds
        );

        String maskedComplaintText =
                contentSafetyService.mask(
                        complaintText
                );

        return coordinator.execute(
                AiComplaintAnalysisSceneEnum.DRAFT,
                currentUser.getId(),
                null,
                order.getId(),
                order.getSchoolId(),
                order.getCampusId(),
                requestId,
                requestHashFields,
                () -> AiComplaintAnalysisContext
                        .builder()
                        .scene(
                                AiComplaintAnalysisSceneEnum
                                        .DRAFT
                                        .getCode()
                        )
                        .orderId(order.getId())
                        .schoolId(order.getSchoolId())
                        .campusId(order.getCampusId())
                        .complaintText(maskedComplaintText)
                        .maskedFacts(
                                factAssembler.draftFacts(
                                        order,
                                        evidenceIds
                                )
                        )
                        .build()
        );
    }

    /**
     * 查询当前有效小程序用户。
     */
    private SysUser getCurrentEnabledUser() {

        Object loginId =
                StpKit.APP.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED
            );
        }

        Long userId;

        try {
            userId = Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED
            );
        }

        SysUser user =
                sysUserMapper.selectById(
                        userId
                );

        if (user == null
                || !NOT_DELETED.equals(
                user.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_NOT_FOUND
            );
        }

        if (!UserStatusEnum.ENABLED
                .getCode()
                .equals(user.getUserStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.APP_USER_DISABLED
            );
        }

        return user;
    }

    /**
     * 在 SQL 中同时校验订单存在性和用户归属。
     *
     * 不区分“订单不存在”和“订单不属于你”，
     * 避免攻击者通过接口探测其他用户的订单。
     */
    private CampusOrder getOwnedOrder(
            Long orderId,
            Long userId) {

        if (orderId == null || orderId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "orderId不合法"
            );
        }

        CampusOrder order =
                campusOrderMapper.selectOne(
                        new LambdaQueryWrapper<CampusOrder>()
                                .eq(
                                        CampusOrder::getId,
                                        orderId
                                )
                                .eq(
                                        CampusOrder::getUserId,
                                        userId
                                )
                                .eq(
                                        CampusOrder::getDeleted,
                                        NOT_DELETED
                                )
                                .last("LIMIT 1")
                );

        if (order == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ORDER_FORBIDDEN
            );
        }

        return order;
    }

    /**
     * 校验投诉证据。
     */
    private List<Long> validateEvidenceFiles(
            List<Long> fileIds,
            Long userId) {

        if (fileIds == null
                || fileIds.isEmpty()) {
            return List.of();
        }

        if (fileIds.size() > MAX_EVIDENCE_COUNT) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉证据文件最多上传9个"
            );
        }

        for (Long fileId : fileIds) {
            if (fileId == null || fileId <= 0) {
                throw new BusinessException(
                        ErrorCodeEnum.PARAM_ERROR,
                        "投诉证据文件ID不合法"
                );
            }
        }

        if (new HashSet<>(fileIds).size()
                != fileIds.size()) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉证据文件不能重复"
            );
        }

        List<Long> normalizedIds =
                new ArrayList<>(fileIds);

        normalizedIds.sort(
                Long::compareTo
        );

        LocalDateTime now =
                LocalDateTime.now();

        List<FileResource> files =
                fileResourceMapper.selectList(
                        new LambdaQueryWrapper<FileResource>()
                                .in(
                                        FileResource::getId,
                                        normalizedIds
                                )
                                .eq(
                                        FileResource::getUploaderId,
                                        userId
                                )
                                .eq(
                                        FileResource::getUploaderType,
                                        FileUploaderTypeEnum
                                                .APP_USER
                                                .getCode()
                                )
                                .eq(
                                        FileResource::getBizType,
                                        COMPLAINT_EVIDENCE_BIZ_TYPE
                                )
                                .eq(
                                        FileResource::getAccessLevel,
                                        FileAccessLevelEnum
                                                .PRIVATE
                                                .getCode()
                                )
                                .eq(
                                        FileResource::getBindStatus,
                                        FileBindStatusEnum
                                                .UNBOUND
                                                .getCode()
                                )
                                .eq(
                                        FileResource::getFileStatus,
                                        FileStatusEnum
                                                .NORMAL
                                                .getCode()
                                )
                                .eq(
                                        FileResource::getDeleted,
                                        NOT_DELETED
                                )
                                .and(wrapper -> wrapper
                                        .isNull(
                                                FileResource::getExpireTime
                                        )
                                        .or()
                                        .gt(
                                                FileResource::getExpireTime,
                                                now
                                        )
                                )
                );

        if (files.size()
                != normalizedIds.size()) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "投诉证据文件不存在、已过期、已绑定或无权访问"
            );
        }

        return normalizedIds;
    }

    private String normalizeRequestId(
            String requestId) {

        if (!StringUtils.hasText(requestId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        String normalized =
                requestId.trim();

        if (normalized.length() < 8
                || normalized.length() > 64) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId长度必须在8到64位之间"
            );
        }

        return normalized;
    }

    private String normalizeComplaintText(
            String complaintText) {

        if (!StringUtils.hasText(complaintText)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉内容不能为空"
            );
        }

        String normalized =
                complaintText.trim();

        if (normalized.length() < 5
                || normalized.length() > 4000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "投诉内容长度必须在5到4000位之间"
            );
        }

        return normalized;
    }

    private String sha256(
            String value) {

        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest
                                    .getInstance("SHA-256")
                                    .digest(
                                            value.getBytes(
                                                    StandardCharsets.UTF_8
                                            )
                                    )
                    );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "投诉文本摘要计算失败"
            );
        }
    }
}