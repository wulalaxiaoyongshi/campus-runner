package com.campus.runner.modules.ai.operations.persistence;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.enums.OpsAiQueryStatusEnum;
import com.campus.runner.modules.ai.mapper.AiOpsQueryMapper;
import com.campus.runner.modules.ai.mapper.AiSessionMapper;
import com.campus.runner.modules.ai.mapper.OpsAiIdempotentRecordMapper;
import com.campus.runner.modules.ai.operations.model.OpsAiQueryExecutionOutcome;
import com.campus.runner.modules.ai.operations.support.OpsAiNoGenerator;
import com.campus.runner.modules.ai.support.OpsMetricQueryResult;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class OpsAiQueryPersistenceService {

    private static final int PROCESSING = 0;
    private static final int SUCCESS = 1;
    private static final int FAILED = 2;
    private static final String SCENE = "OPS_ASSISTANT";

    private final OpsAiIdempotentRecordMapper idempotentMapper;
    private final AiOpsQueryMapper queryMapper;
    private final AiSessionMapper sessionMapper;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Value("${campus-runner.ai.operations.processing-lease-seconds:180}")
    private long processingLeaseSeconds;

    @Value("${campus-runner.ai.operations.idempotency-expire-hours:24}")
    private long idempotencyExpireHours;

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public OpsAiQueryClaimResult claim(
            OpsAiQueryClaimCommand command) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime idempotencyExpire = now.plusHours(
                Math.max(1, idempotencyExpireHours)
        );
        String key = buildKey(command);

        int inserted = idempotentMapper.tryInsert(
                key,
                IdempotentBizTypeEnum.AI_OPS_QUERY.getCode(),
                command.requestHash(),
                idempotencyExpire,
                command.adminId()
        );
        if (inserted == 1) {
            return createNew(command, key, now);
        }

        OpsAiIdempotentSnapshot snapshot =
                idempotentMapper.selectByKeyForUpdate(key);
        if (snapshot == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI幂等记录读取失败"
            );
        }
        if (!command.requestHash().equals(snapshot.getRequestHash())) {
            throw new BusinessException(
                    OpsAiErrorCode.IDEMPOTENCY_REQUEST_CONFLICT
            );
        }

        AiOpsQuery query = queryMapper
                .selectByAdminSessionRequestForUpdate(
                        command.adminId(),
                        command.sessionId(),
                        command.requestId()
                );
        if (snapshot.getProcessStatus() == SUCCESS) {
            return replay(query);
        }
        if (query == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等记录存在但运营AI查询记录不存在"
            );
        }

        if (OpsAiQueryStatusEnum.SUCCESS.getCode()
                .equals(query.getStatus())) {
            idempotentMapper.markSuccess(
                    key,
                    command.requestHash(),
                    responseSummary(query.getId()),
                    command.adminId(),
                    now
            );
            return replay(query);
        }

        if (snapshot.getProcessStatus() == PROCESSING
                && OpsAiQueryStatusEnum.PROCESSING.getCode()
                .equals(query.getStatus())) {
            if (query.getProcessingExpireTime() != null
                    && query.getProcessingExpireTime().isAfter(now)) {
                throw new BusinessException(
                        OpsAiErrorCode.QUERY_PROCESSING
                );
            }
            return reclaimProcessing(command, query, now);
        }

        if (snapshot.getProcessStatus() == FAILED
                || OpsAiQueryStatusEnum.FAILED.getCode()
                .equals(query.getStatus())
                || OpsAiQueryStatusEnum.BLOCKED.getCode()
                .equals(query.getStatus())) {
            int reset = idempotentMapper.resetFailed(
                    key,
                    command.requestHash(),
                    idempotencyExpire,
                    command.adminId(),
                    now
            );
            if (snapshot.getProcessStatus() == FAILED && reset != 1) {
                throw new BusinessException(
                        OpsAiErrorCode.QUERY_CONCURRENT_CHANGED
                );
            }
            return restartFailed(command, query, now);
        }

        throw new BusinessException(
                OpsAiErrorCode.QUERY_CONCURRENT_CHANGED
        );
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public AiOpsQuery completeSuccess(
            OpsAiQueryClaimCommand command,
            Long queryId,
            String processingToken,
            OpsAiQueryExecutionOutcome outcome) {
        LocalDateTime now = LocalDateTime.now(clock);
        int updated = queryMapper.markSuccess(
                queryId,
                command.adminId(),
                processingToken,
                outcome.answer(),
                preview(outcome.answer()),
                json(outcome.plan()),
                json(metricCodes(outcome.metricResults())),
                json(outcome.filtersApplied()),
                json(outcome.chartSpec()),
                json(outcome.series()),
                outcome.dataAsOf(),
                outcome.confidence(),
                json(outcome.limitations()),
                json(outcome.toolCalls()),
                outcome.modelProfileCode(),
                outcome.modelName(),
                outcome.promptVersion(),
                outcome.inputTokens(),
                outcome.outputTokens(),
                outcome.latencyMs(),
                now
        );
        if (updated != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_CONCURRENT_CHANGED
            );
        }

        sessionMapper.touchLastQuery(
                command.sessionId(),
                command.adminId(),
                SCENE,
                now
        );

        int idempotentUpdated = idempotentMapper.markSuccess(
                buildKey(command),
                command.requestHash(),
                responseSummary(queryId),
                command.adminId(),
                now
        );
        if (idempotentUpdated != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI幂等成功状态更新失败"
            );
        }

        return queryMapper.selectById(queryId);
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public void completeFailure(
            OpsAiQueryClaimCommand command,
            Long queryId,
            String processingToken,
            String targetStatus,
            Integer errorCode,
            String errorMessage,
            long latencyMs) {
        LocalDateTime now = LocalDateTime.now(clock);
        int queryUpdated = queryMapper.markFailedOrBlocked(
                queryId,
                command.adminId(),
                processingToken,
                targetStatus,
                errorCode == null ? null : String.valueOf(errorCode),
                truncate(errorMessage, 512),
                Math.max(0, latencyMs),
                now
        );
        if (queryUpdated == 1) {
            idempotentMapper.markFailed(
                    buildKey(command),
                    command.requestHash(),
                    command.adminId(),
                    now
            );
        } else {
            log.warn(
                    "运营AI失败状态未更新，可能已被其他执行器接管, queryId={}, token={}",
                    queryId,
                    processingToken
            );
        }
    }

    private OpsAiQueryClaimResult createNew(
            OpsAiQueryClaimCommand command,
            String key,
            LocalDateTime now) {
        String token = newToken();
        AiOpsQuery query = new AiOpsQuery();
        query.setQueryNo(OpsAiNoGenerator.queryNo(clock));
        query.setSessionId(command.sessionId());
        query.setAdminId(command.adminId());
        query.setSchoolId(command.scope().getSchoolId());
        query.setCampusId(command.scope().getCampusId());
        query.setQuestion(command.question());
        query.setStatus(OpsAiQueryStatusEnum.PROCESSING.getCode());
        query.setRequestId(command.requestId());
        query.setIdempotencyKey(command.idempotencyKey());
        query.setRequestHash(command.requestHash());
        query.setTraceId(command.traceId());
        query.setStreamMode(command.streamMode());
        query.setProcessingToken(token);
        query.setProcessingExpireTime(leaseExpire(now));
        query.setVersion(0);
        queryMapper.insert(query);

        if (query.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI查询记录创建失败"
            );
        }
        int bound = idempotentMapper.bindBusiness(
                key,
                query.getId(),
                query.getQueryNo(),
                command.adminId(),
                now
        );
        if (bound != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI幂等记录绑定业务失败"
            );
        }
        return new OpsAiQueryClaimResult(
                OpsAiQueryClaimMode.EXECUTE,
                query,
                token
        );
    }

    private OpsAiQueryClaimResult reclaimProcessing(
            OpsAiQueryClaimCommand command,
            AiOpsQuery query,
            LocalDateTime now) {
        String token = newToken();
        int updated = queryMapper.claimProcessing(
                query.getId(),
                command.adminId(),
                query.getVersion(),
                token,
                leaseExpire(now),
                command.traceId(),
                command.streamMode(),
                now
        );
        if (updated != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_CONCURRENT_CHANGED
            );
        }
        query.setProcessingToken(token);
        query.setProcessingExpireTime(leaseExpire(now));
        return new OpsAiQueryClaimResult(
                OpsAiQueryClaimMode.EXECUTE,
                query,
                token
        );
    }

    private OpsAiQueryClaimResult restartFailed(
            OpsAiQueryClaimCommand command,
            AiOpsQuery query,
            LocalDateTime now) {
        String token = newToken();
        int updated = queryMapper.restartForRetry(
                query.getId(),
                command.adminId(),
                query.getVersion(),
                token,
                leaseExpire(now),
                command.traceId(),
                command.streamMode(),
                now
        );
        if (updated != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.QUERY_CONCURRENT_CHANGED
            );
        }
        query.setStatus(OpsAiQueryStatusEnum.PROCESSING.getCode());
        query.setProcessingToken(token);
        query.setProcessingExpireTime(leaseExpire(now));
        return new OpsAiQueryClaimResult(
                OpsAiQueryClaimMode.EXECUTE,
                query,
                token
        );
    }

    private OpsAiQueryClaimResult replay(AiOpsQuery query) {
        if (query == null
                || !OpsAiQueryStatusEnum.SUCCESS.getCode()
                .equals(query.getStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等成功记录与查询结果状态不一致"
            );
        }
        return new OpsAiQueryClaimResult(
                OpsAiQueryClaimMode.REPLAY,
                query,
                null
        );
    }

    private String buildKey(OpsAiQueryClaimCommand command) {
        String key = "AI_OPS:QUERY:"
                + command.adminId()
                + ":"
                + command.sessionId()
                + ":"
                + command.idempotencyKey();
        if (key.length() > 128) {
            throw new BusinessException(
                    OpsAiErrorCode.IDEMPOTENCY_KEY_INVALID
            );
        }
        return key;
    }

    private LocalDateTime leaseExpire(LocalDateTime now) {
        return now.plusSeconds(Math.max(30, processingLeaseSeconds));
    }

    private String newToken() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private List<String> metricCodes(
            List<OpsMetricQueryResult> results) {
        if (results == null) {
            return List.of();
        }
        return results.stream()
                .map(OpsMetricQueryResult::getMetricCode)
                .toList();
    }

    private String responseSummary(Long queryId) {
        return json(Map.of("queryId", queryId));
    }

    private String preview(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        return normalized.length() <= 512
                ? normalized
                : normalized.substring(0, 512);
    }

    private String json(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "运营AI结果序列化失败"
            );
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null || value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
