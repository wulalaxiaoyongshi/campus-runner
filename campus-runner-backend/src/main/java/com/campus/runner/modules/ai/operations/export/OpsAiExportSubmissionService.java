package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.admin.entity.AdminUser;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.ai.dto.OpsAiExportRequest;
import com.campus.runner.modules.ai.entity.AiOpsExportJob;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiExportFormatEnum;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.mapper.AiOpsExportJobMapper;
import com.campus.runner.modules.ai.mapper.AiOpsQueryMapper;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.entity.OutboxEvent;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 创建导出任务，并在同一事务写 Outbox。
 */
@Service
@RequiredArgsConstructor
public class OpsAiExportSubmissionService {

    private final AdminUserMapper adminUserMapper;
    private final AiOpsQueryMapper aiOpsQueryMapper;
    private final AiOpsExportJobMapper exportJobMapper;
    private final IdempotentService idempotentService;
    private final OutboxEventCreateService outboxEventCreateService;
    private final OpsAiExportProperties properties;
    private final OpsAiExportNoGenerator noGenerator;
    private final ObjectMapper objectMapper;

    @Transactional(rollbackFor = Exception.class)
    public AsyncJobSummaryVO submit(
            Long queryId,
            String idempotencyKey,
            OpsAiExportRequest request
    ) {
        AdminUser admin = currentEnabledAdmin();
        String requestId =
                normalizeRequest(idempotencyKey, request);

        AiOpsQuery query = requireExportableQuery(
                queryId,
                admin
        );

        String requestHash = requestHash(
                queryId,
                admin.getId(),
                requestId,
                request
        );

        String key = "AI_OPS:EXPORT:"
                + admin.getId()
                + ":"
                + queryId
                + ":"
                + requestId;

        return idempotentService.execute(
                key,
                IdempotentBizTypeEnum.AI_OPS_EXPORT.getCode(),
                queryId,
                query.getQueryNo(),
                requestHash,
                LocalDateTime.now().plusHours(24),
                admin.getId(),
                AsyncJobSummaryVO.class,
                () -> createJobAndOutbox(
                        query,
                        admin,
                        requestId,
                        requestHash,
                        request
                )
        );
    }

    private AsyncJobSummaryVO createJobAndOutbox(
            AiOpsQuery query,
            AdminUser admin,
            String requestId,
            String requestHash,
            OpsAiExportRequest request
    ) {
        LocalDateTime now = LocalDateTime.now();

        AiOpsExportJob job = new AiOpsExportJob();
        job.setJobNo(noGenerator.nextJobNo());
        job.setQueryId(query.getId());
        job.setAdminId(admin.getId());
        job.setSchoolId(query.getSchoolId());
        job.setCampusId(query.getCampusId());
        job.setRequestId(requestId);
        job.setIdempotencyKey(requestId);
        job.setRequestHash(requestHash);
        job.setTraceId(query.getTraceId());
        job.setFormat(
                OpsAiExportFormatEnum.normalize(
                        request.getFormat()
                )
        );
        job.setIncludeChart(
                Boolean.TRUE.equals(request.getIncludeChart())
                        ? 1
                        : 0
        );
        job.setJobStatus("PENDING");
        job.setProgress(0);
        job.setRetryCount(0);
        job.setMaxRetryCount(
                Math.max(1, properties.getMaxRetryCount())
        );
        job.setVersion(0);
        job.setCreateTime(now);
        job.setUpdateTime(now);
        job.setCreateUser(admin.getId());
        job.setUpdateUser(admin.getId());
        job.setDeleted(0L);

        int rows = exportJobMapper.insert(job);
        if (rows != 1 || job.getId() == null) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_FILE_GENERATE_FAILED,
                    "导出任务创建失败"
            );
        }

        OpsAiExportMessage message =
                OpsAiExportMessage.builder()
                        .jobId(job.getId())
                        .jobNo(job.getJobNo())
                        .queryId(job.getQueryId())
                        .adminId(job.getAdminId())
                        .schoolId(job.getSchoolId())
                        .campusId(job.getCampusId())
                        .requestId(job.getRequestId())
                        .format(job.getFormat())
                        .includeChart(
                                Integer.valueOf(1)
                                        .equals(job.getIncludeChart())
                        )
                        .traceId(job.getTraceId())
                        .createdAt(now)
                        .build();

        OutboxEventCreateCommand command =
                new OutboxEventCreateCommand();
        command.setSchoolId(job.getSchoolId());
        command.setCampusId(job.getCampusId());
        command.setEventKey(
                OpsAiExportConstant.EVENT_KEY_PREFIX
                        + job.getId()
        );
        command.setEventType(
                OpsAiExportConstant.EVENT_TYPE
        );
        command.setAggregateType(
                OpsAiExportConstant.AGGREGATE_TYPE
        );
        command.setAggregateId(job.getId());
        command.setAggregateNo(job.getJobNo());
        command.setMqTopic(properties.getTopic());
        command.setMqTag(properties.getTag());
        command.setMqKeys(
                OpsAiExportConstant.MQ_KEYS_PREFIX
                        + job.getId()
        );
        command.setPayload(message);
        command.setScheduledTime(now);
        command.setMaxRetryCount(
                Math.max(1, properties.getMaxRetryCount())
        );
        command.setOperatorId(admin.getId());

        OutboxEvent event =
                outboxEventCreateService.createOrGetEvent(
                        command
                );

        if (event == null || event.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.OUTBOX_EVENT_PUBLISH_FAILED,
                    "运营AI导出Outbox事件创建失败"
            );
        }

        int bindRows = exportJobMapper.bindOutboxEvent(
                job.getId(),
                event.getId(),
                admin.getId(),
                now
        );
        if (bindRows != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_CONCURRENT_CHANGED,
                    "导出任务绑定Outbox事件失败"
            );
        }

        return AsyncJobSummaryVO.builder()
                .jobId(job.getId())
                .jobType(OpsAiExportConstant.JOB_TYPE)
                .status("PENDING")
                .progress(0)
                .createdAt(now)
                .build();
    }

    private AiOpsQuery requireExportableQuery(
            Long queryId,
            AdminUser admin
    ) {
        if (queryId == null || queryId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "queryId不合法"
            );
        }

        AiOpsQuery query =
                aiOpsQueryMapper.selectById(queryId);

        if (query == null
                || (query.getDeleted() != null
                && query.getDeleted() != 0L)) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_NOT_FOUND
            );
        }

        boolean superAdmin =
                Integer.valueOf(1)
                        .equals(admin.getSuperAdminFlag());

        if (!superAdmin
                && !Objects.equals(
                query.getAdminId(),
                admin.getId())) {
            throw new BusinessException(
                    OpsAiErrorCode.DATA_SCOPE_FORBIDDEN
            );
        }

        if (!OpsAiQueryStatusEnum.SUCCESS
                .getCode()
                .equals(query.getStatus())) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_QUERY_NOT_READY
            );
        }

        return query;
    }

    private String normalizeRequest(
            String header,
            OpsAiExportRequest request
    ) {
        if (request == null
                || !StringUtils.hasText(
                request.getRequestId())) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "requestId不能为空"
            );
        }

        String requestId =
                request.getRequestId().trim();
        String idempotencyKey =
                StringUtils.hasText(header)
                        ? header.trim()
                        : null;

        if (requestId.length() < 8
                || requestId.length() > 64
                || idempotencyKey == null
                || !requestId.equals(idempotencyKey)) {
            throw new BusinessException(
                    OpsAiErrorCode.REQUEST_ID_NOT_MATCH
            );
        }

        String format =
                OpsAiExportFormatEnum.normalize(
                        request.getFormat()
                );
        if (format == null) {
            throw new BusinessException(
                    OpsAiErrorCode.UNSUPPORTED_EXPORT_FORMAT
            );
        }

        request.setRequestId(requestId);
        request.setFormat(format);
        return requestId;
    }

    private AdminUser currentEnabledAdmin() {
        StpKit.ADMIN.checkLogin();
        Long adminId =
                StpKit.ADMIN.getLoginIdAsLong();

        AdminUser admin =
                adminUserMapper.selectById(adminId);

        if (admin == null
                || (admin.getDeleted() != null
                && admin.getDeleted() != 0L)
                || !Integer.valueOf(1)
                .equals(admin.getAdminStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.FORBIDDEN,
                    "管理员不可用"
            );
        }
        return admin;
    }

    private String requestHash(
            Long queryId,
            Long adminId,
            String requestId,
            OpsAiExportRequest request
    ) {
        try {
            Map<String, Object> payload =
                    new LinkedHashMap<>();
            payload.put("queryId", queryId);
            payload.put("adminId", adminId);
            payload.put("requestId", requestId);
            payload.put("format", request.getFormat());
            payload.put(
                    "includeChart",
                    Boolean.TRUE.equals(
                            request.getIncludeChart()
                    )
            );

            byte[] bytes = MessageDigest
                    .getInstance("SHA-256")
                    .digest(
                            objectMapper.writeValueAsString(payload)
                                    .getBytes(
                                            StandardCharsets.UTF_8
                                    )
                    );
            return HexFormat.of().formatHex(bytes);
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "导出请求摘要生成失败"
            );
        }
    }
}
