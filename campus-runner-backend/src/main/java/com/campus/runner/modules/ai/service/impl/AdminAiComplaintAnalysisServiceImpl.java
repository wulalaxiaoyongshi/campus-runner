package com.campus.runner.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.ai.dto.AiComplaintAnalysisFeedbackRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.entity.AiComplaintAnalysis;
import com.campus.runner.modules.ai.entity.AiComplaintAnalysisFeedback;
import com.campus.runner.modules.ai.enums.AiComplaintAnalysisSceneEnum;
import com.campus.runner.modules.ai.enums.AiComplaintAnalysisStatusEnum;
import com.campus.runner.modules.ai.enums.AiComplaintFeedbackTypeEnum;
import com.campus.runner.modules.ai.mapper.AiComplaintAnalysisFeedbackMapper;
import com.campus.runner.modules.ai.mapper.AiComplaintAnalysisMapper;
import com.campus.runner.modules.ai.service.AdminAiComplaintAnalysisService;
import com.campus.runner.modules.ai.support.AiComplaintAnalysisContext;
import com.campus.runner.modules.ai.support.AiComplaintAnalysisCoordinator;
import com.campus.runner.modules.ai.support.AiComplaintContentSafetyService;
import com.campus.runner.modules.ai.support.AiComplaintFactAssembler;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;
import com.campus.runner.modules.log.service.AdminOperationLogService;
import com.campus.runner.modules.order.entity.CampusOrder;
import com.campus.runner.modules.order.entity.OrderComplaint;
import com.campus.runner.modules.order.mapper.CampusOrderMapper;
import com.campus.runner.modules.order.mapper.OrderComplaintMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 后台投诉 AI 分析服务。
 *
 * 核心原则：
 * 1. AI 只提供辅助建议，不能执行退款、处罚或信用调整。
 * 2. 管理员必须通过学校/校区数据权限校验。
 * 3. 模型调用不能包在数据库长事务中。
 * 4. 反馈接口通过锁定分析记录防止并发重复写入。
 * 5. 查询只返回最新成功结果。
 */
@Service
@RequiredArgsConstructor
public class AdminAiComplaintAnalysisServiceImpl
        implements AdminAiComplaintAnalysisService {

    private static final Integer ADMIN_ENABLED = 1;

    private static final Integer SUPER_ADMIN = 1;

    private static final Long NOT_DELETED = 0L;

    private final OrderComplaintMapper orderComplaintMapper;

    private final CampusOrderMapper campusOrderMapper;

    private final AdminUserMapper adminUserMapper;

    private final AiComplaintAnalysisMapper analysisMapper;

    private final AiComplaintAnalysisFeedbackMapper feedbackMapper;

    private final AiComplaintAnalysisCoordinator coordinator;

    private final AiComplaintFactAssembler factAssembler;

    private final AiComplaintContentSafetyService contentSafetyService;

    private final AdminOperationLogService operationLogService;

    private final MeterRegistry meterRegistry;

    @Override
    public AiComplaintAnalysisVO generate(Long complaintId, AiRequestIdBody request) {

        return generateInternal(
                complaintId,
                request,
                AiComplaintAnalysisSceneEnum.ADMIN
        );
    }

    @Override
    public AiComplaintAnalysisVO getLatest(
            Long complaintId) {

        AdminUser admin =
                currentAdmin();

        OrderComplaint complaint =
                getComplaint(
                        complaintId
                );

        checkScope(
                admin,
                complaint.getSchoolId(),
                complaint.getCampusId()
        );

        AiComplaintAnalysisVO result =
                coordinator.latest(
                        complaintId
                );

        operationLogService.recordSuccess(
                admin,
                "投诉AI分析",
                "QUERY",
                complaintId,
                complaint.getComplaintNo(),
                "queryLatest=true",
                "analysisId=" + result.getAnalysisId()
        );

        return result;
    }

    @Override
    public AiComplaintAnalysisVO regenerate(
            Long complaintId,
            AiRequestIdBody request) {

        meterRegistry.counter(
                "campus_ai_complaint_analysis_regenerate_total"
        ).increment();

        return generateInternal(
                complaintId,
                request,
                AiComplaintAnalysisSceneEnum.REGENERATE
        );
    }

    /**
     * 保存或修改管理员反馈。
     *
     * 先锁定 ai_complaint_analysis 主记录。
     * 即使反馈记录当前不存在，不同并发请求也会被主记录行锁串行化，
     * 避免两个请求同时查询不到反馈记录并重复插入。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean feedback(
            Long analysisId,
            AiComplaintAnalysisFeedbackRequest request) {

        AdminUser admin =
                currentAdmin();

        /*
         * 必须使用 FOR UPDATE。
         * 不能先 coordinator.load() 再插入反馈，
         * 否则不存在反馈记录时存在并发插入窗口。
         */
        AiComplaintAnalysis analysis =
                analysisMapper.selectByIdForUpdate(
                        analysisId
                );

        if (analysis == null
                || !NOT_DELETED.equals(
                analysis.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND
            );
        }

        if (analysis.getComplaintId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_NOT_FOUND,
                    "投诉草稿分析不能提交后台投诉处理反馈"
            );
        }

        if (!AiComplaintAnalysisStatusEnum
                .SUCCESS
                .getCode()
                .equals(analysis.getAnalysisStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_ANALYSIS_CONFLICT,
                    "只有分析成功的记录才能提交反馈"
            );
        }

        checkScope(
                admin,
                analysis.getSchoolId(),
                analysis.getCampusId()
        );

        String feedbackType =
                normalizeFeedbackType(
                        request.getFeedbackType()
                );

        if (!AiComplaintFeedbackTypeEnum.isValid(
                feedbackType)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_FEEDBACK_INVALID
            );
        }

        String comment =
                normalizeComment(
                        request.getComment()
                );

        if (comment != null) {
            contentSafetyService.validate(
                    comment
            );

            comment =
                    contentSafetyService.mask(
                            comment
                    );
        }

        /*
         * 由于分析主记录已经被 FOR UPDATE 锁定，
         * 同一分析记录的反馈请求会串行执行。
         */
        AiComplaintAnalysisFeedback feedback =
                feedbackMapper.selectForUpdate(
                        analysisId,
                        admin.getId()
                );

        if (feedback == null) {
            feedback =
                    new AiComplaintAnalysisFeedback();

            feedback.setSchoolId(
                    analysis.getSchoolId()
            );
            feedback.setCampusId(
                    analysis.getCampusId()
            );
            feedback.setAnalysisId(
                    analysisId
            );
            feedback.setAdminId(
                    admin.getId()
            );
            feedback.setFeedbackType(
                    feedbackType
            );
            feedback.setComment(
                    comment
            );
            feedback.setCreateUser(
                    admin.getId()
            );
            feedback.setUpdateUser(
                    admin.getId()
            );
            feedback.setDeleted(
                    NOT_DELETED
            );

            int insertRows =
                    feedbackMapper.insert(
                            feedback
                    );

            if (insertRows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "AI分析反馈保存失败"
                );
            }
        } else {
            feedback.setFeedbackType(
                    feedbackType
            );
            feedback.setComment(
                    comment
            );
            feedback.setUpdateUser(
                    admin.getId()
            );

            int updateRows =
                    feedbackMapper.updateById(
                            feedback
                    );

            if (updateRows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "AI分析反馈更新失败"
                );
            }
        }

        meterRegistry.counter(
                "campus_ai_complaint_analysis_feedback_total",
                "feedbackType",
                feedbackType
        ).increment();

        if (AiComplaintFeedbackTypeEnum
                .UNSAFE
                .name()
                .equals(feedbackType)) {

            meterRegistry.counter(
                    "campus_ai_complaint_analysis_unsafe_feedback_total"
            ).increment();
        }

        operationLogService.recordSuccess(
                admin,
                "投诉AI分析",
                "FEEDBACK",
                analysisId,
                analysis.getAnalysisNo(),
                "feedbackType=" + feedbackType,
                "accepted=true"
        );

        return Boolean.TRUE;
    }

    private AiComplaintAnalysisVO generateInternal(
            Long complaintId,
            AiRequestIdBody request,
            AiComplaintAnalysisSceneEnum scene) {

        if (request == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求参数不能为空"
            );
        }

        String requestId = normalizeRequestId(request.getRequestId());

        AdminUser admin = currentAdmin();

        OrderComplaint complaint = getComplaint(complaintId);

        checkScope(admin, complaint.getSchoolId(), complaint.getCampusId());

        CampusOrder order = campusOrderMapper.selectOne(
                        new LambdaQueryWrapper<CampusOrder>()
                                .eq(
                                        CampusOrder::getId,
                                        complaint.getOrderId()
                                )
                                .eq(
                                        CampusOrder::getDeleted,
                                        NOT_DELETED
                                )
                                .last("LIMIT 1")
                );

        if (order == null) {
            throw new BusinessException(
                    ErrorCodeEnum.ORDER_NOT_FOUND
            );
        }

        /*
         * 防止数据库异常数据导致跨学校、跨校区事实进入 AI Prompt。
         */
        if (!Objects.equals(order.getSchoolId(), complaint.getSchoolId())
                || !Objects.equals(order.getCampusId(), complaint.getCampusId())) {

            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "投诉与订单所属学校或校区不一致"
            );
        }

        String complaintContent = normalizeComplaintContent(complaint.getComplaintContent());

        contentSafetyService.validate(complaintContent);

        /*
         * 将当前投诉事实摘要加入 requestHash。
         *
         * 当同一个 requestId 被错误地用于不同投诉内容时，
         * IdempotentService 会发现 requestHash 不一致并拒绝复用。
         */
        Map<String, Object> requestHashFields = new LinkedHashMap<>();

        requestHashFields.put(
                "operation",
                scene.getCode()
        );
        requestHashFields.put(
                "requestId",
                requestId
        );
        requestHashFields.put(
                "complaintId",
                complaintId
        );
        requestHashFields.put(
                "complaintContentHash",
                sha256(complaintContent)
        );
        requestHashFields.put(
                "complaintStatus",
                complaint.getComplaintStatus()
        );
        requestHashFields.put(
                "complaintUpdateTime",
                complaint.getUpdateTime()
        );
        requestHashFields.put(
                "orderId",
                order.getId()
        );
        requestHashFields.put(
                "orderStatus",
                order.getOrderStatus()
        );
        requestHashFields.put(
                "orderUpdateTime",
                order.getUpdateTime()
        );

        AiComplaintAnalysisVO result =
                coordinator.execute(
                        scene,
                        admin.getId(),
                        complaintId,
                        order.getId(),
                        complaint.getSchoolId(),
                        complaint.getCampusId(),
                        requestId,
                        requestHashFields,
                        () -> AiComplaintAnalysisContext
                                .builder()
                                .scene(scene.getCode())
                                .complaintId(complaintId)
                                .orderId(order.getId())
                                .schoolId(
                                        complaint.getSchoolId()
                                )
                                .campusId(
                                        complaint.getCampusId()
                                )
                                .complaintText(
                                        contentSafetyService.mask(
                                                complaintContent
                                        )
                                )
                                .maskedFacts(
                                        factAssembler.adminFacts(
                                                complaint,
                                                order
                                        )
                                )
                                .build()
                );

        operationLogService.recordSuccess(
                admin,
                "投诉AI分析",
                scene == AiComplaintAnalysisSceneEnum.ADMIN
                        ? "GENERATE"
                        : "REGENERATE",
                complaintId,
                complaint.getComplaintNo(),
                "requestId=" + requestId,
                "analysisId=" + result.getAnalysisId()
        );

        return result;
    }

    private OrderComplaint getComplaint(
            Long complaintId) {

        if (complaintId == null
                || complaintId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "complaintId不合法"
            );
        }

        OrderComplaint complaint =
                orderComplaintMapper.selectOne(
                        new LambdaQueryWrapper<OrderComplaint>()
                                .eq(
                                        OrderComplaint::getId,
                                        complaintId
                                )
                                .eq(
                                        OrderComplaint::getDeleted,
                                        NOT_DELETED
                                )
                                .last("LIMIT 1")
                );

        if (complaint == null) {
            /*
             * 使用项目中已有的 42001，
             * 不新增重复投诉不存在错误码。
             */
            throw new BusinessException(
                    ErrorCodeEnum.COMPLAINT_NOT_FOUND
            );
        }

        return complaint;
    }

    private AdminUser currentAdmin() {

        Object loginId = StpKit.ADMIN.getLoginId();

        if (loginId == null) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED
            );
        }

        Long adminId;

        try {
            adminId = Long.valueOf(
                    loginId.toString()
            );
        } catch (NumberFormatException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.UNAUTHORIZED
            );
        }

        AdminUser admin =
                adminUserMapper.selectById(
                        adminId
                );

        if (admin == null
                || !NOT_DELETED.equals(
                admin.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_NOT_FOUND
            );
        }

        if (!ADMIN_ENABLED.equals(
                admin.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.USER_DISABLED
            );
        }

        return admin;
    }

    /**
     * 管理员数据范围校验。
     *
     * 规则：
     * 1. 超级管理员可以访问所有学校和校区。
     * 2. 非超级管理员必须属于同一学校。
     * 3. 管理员 campusId 为空，表示学校级管理员。
     * 4. 管理员 campusId 非空，只能访问指定校区。
     */
    private void checkScope(
            AdminUser admin,
            Long schoolId,
            Long campusId) {

        if (SUPER_ADMIN.equals(
                admin.getSuperAdminFlag())) {
            return;
        }

        if (admin.getSchoolId() == null
                || !Objects.equals(
                admin.getSchoolId(),
                schoolId)) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限访问其他学校的数据"
            );
        }

        if (admin.getCampusId() != null
                && !Objects.equals(
                admin.getCampusId(),
                campusId)) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "无权限访问其他校区的数据"
            );
        }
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

    private String normalizeComplaintContent(
            String content) {

        if (!StringUtils.hasText(content)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE,
                    "投诉内容为空，无法执行AI分析"
            );
        }

        String normalized =
                content.trim();

        if (normalized.length() > 4000) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE,
                    "投诉内容长度超过AI分析限制"
            );
        }

        return normalized;
    }

    private String normalizeFeedbackType(
            String feedbackType) {

        if (!StringUtils.hasText(feedbackType)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_COMPLAINT_FEEDBACK_INVALID,
                    "feedbackType不能为空"
            );
        }

        return feedbackType
                .trim()
                .toUpperCase();
    }

    private String normalizeComment(
            String value) {

        if (!StringUtils.hasText(value)) {
            return null;
        }

        String normalized =
                value.trim();

        if (normalized.length() > 1000) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "反馈备注长度不能超过1000位"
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
                    "投诉事实摘要计算失败"
            );
        }
    }
}