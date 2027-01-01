package com.campus.runner.modules.ai.operations.persistence;

import com.campus.runner.modules.ai.entity.AiOpsExportJob;
import com.campus.runner.modules.ai.entity.AiOpsQuery;
import com.campus.runner.modules.ai.enums.OpsAiExportJobStatusEnum;
import com.campus.runner.modules.ai.mapper.AiOpsExportJobMapper;
import com.campus.runner.modules.ai.operations.support.OpsAiNoGenerator;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OpsAiExportPersistenceService {

    public static final String JOB_TYPE = "OPS_AI_QUERY_EXPORT";

    private final AiOpsExportJobMapper exportJobMapper;
    private final IdempotentService idempotentService;
    private final Clock clock;

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            rollbackFor = Exception.class
    )
    public AsyncJobSummaryVO createIdempotently(
            AiOpsQuery query,
            Long adminId,
            String requestId,
            String idempotencyKey,
            String requestHash,
            String format,
            boolean includeChart,
            String traceId) {
        return idempotentService.execute(
                buildKey(adminId, query.getId(), idempotencyKey),
                IdempotentBizTypeEnum.AI_OPS_EXPORT.getCode(),
                query.getId(),
                query.getQueryNo(),
                requestHash,
                LocalDateTime.now(clock).plusHours(24),
                adminId,
                AsyncJobSummaryVO.class,
                () -> createJob(
                        query,
                        adminId,
                        requestId,
                        idempotencyKey,
                        requestHash,
                        format,
                        includeChart,
                        traceId
                )
        );
    }

    private AsyncJobSummaryVO createJob(
            AiOpsQuery query,
            Long adminId,
            String requestId,
            String idempotencyKey,
            String requestHash,
            String format,
            boolean includeChart,
            String traceId) {
        AiOpsExportJob job = new AiOpsExportJob();
        job.setJobNo(OpsAiNoGenerator.exportJobNo(clock));
        job.setQueryId(query.getId());
        job.setAdminId(adminId);
        job.setSchoolId(query.getSchoolId());
        job.setCampusId(query.getCampusId());
        job.setRequestId(requestId);
        job.setIdempotencyKey(idempotencyKey);
        job.setRequestHash(requestHash);
        job.setTraceId(traceId);
        job.setFormat(format);
        job.setIncludeChart(includeChart ? 1 : 0);
        job.setJobStatus(
                OpsAiExportJobStatusEnum.PENDING.getCode()
        );
        job.setProgress(0);
        job.setVersion(0);
        exportJobMapper.insert(job);
        return AsyncJobSummaryVO.builder()
                .jobId(job.getId())
                .jobType(JOB_TYPE)
                .status(job.getJobStatus())
                .progress(job.getProgress())
                .createdAt(job.getCreateTime())
                .build();
    }

    private String buildKey(
            Long adminId,
            Long queryId,
            String idempotencyKey) {
        return "AI_OPS:EXPORT:"
                + adminId
                + ":"
                + queryId
                + ":"
                + idempotencyKey;
    }
}
