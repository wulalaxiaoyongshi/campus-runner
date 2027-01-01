package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.entity.AiOpsExportJob;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import com.campus.runner.modules.ai.mapper.AiOpsExportJobMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class OpsAiExportConsumeServiceImpl
        implements OpsAiExportConsumeService {

    private final AiOpsExportJobMapper exportJobMapper;
    private final OpsAiExportDocumentLoader documentLoader;
    private final OpsAiExportGeneratorRegistry generatorRegistry;
    private final OpsAiExportFilePersistenceService filePersistenceService;
    private final OpsAiExportProperties properties;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;
    private final MeterRegistry meterRegistry;

    @Override
    public OpsAiExportConsumeResult consume(
            MessageExt messageExt
    ) {
        OpsAiExportMessage message =
                parseMessage(messageExt);

        return processJob(
                message.getJobId(),
                "ROCKETMQ"
        );
    }

    @Override
    public OpsAiExportConsumeResult processJob(
            Long jobId,
            String source
    ) {
        long started = System.nanoTime();
        String token = UUID.randomUUID().toString();

        AiOpsExportJob claimed =
                claim(jobId, token);

        if (claimed == null) {
            AiOpsExportJob current =
                    exportJobMapper.selectById(jobId);

            boolean success = current != null
                    && "SUCCESS".equals(
                    current.getJobStatus()
            );

            return OpsAiExportConsumeResult.builder()
                    .jobId(jobId)
                    .jobNo(current == null
                            ? null
                            : current.getJobNo())
                    .success(success)
                    .skipped(true)
                    .fileId(current == null
                            ? null
                            : current.getFileId())
                    .message(success
                            ? "导出任务已完成，跳过重复消息"
                            : "导出任务当前不可抢占")
                    .build();
        }

        try {
            updateProgress(
                    claimed,
                    token,
                    20
            );

            OpsAiExportDocument document =
                    documentLoader.load(
                            claimed.getQueryId()
                    );

            updateProgress(
                    claimed,
                    token,
                    45
            );

            OpsAiExportFileGenerator generator =
                    generatorRegistry.get(
                            claimed.getFormat()
                    );

            OpsAiGeneratedArtifact artifact =
                    generator.generate(
                            document,
                            Integer.valueOf(1)
                                    .equals(
                                            claimed.getIncludeChart()
                                    )
                    );

            if (artifact.bytes() == null
                    || artifact.bytes().length == 0
                    || artifact.bytes().length
                    > properties.getMaxFileSizeBytes()) {
                throw new BusinessException(
                        OpsAiErrorCode.EXPORT_FILE_GENERATE_FAILED,
                        "导出文件为空或超过大小限制"
                );
            }

            updateProgress(
                    claimed,
                    token,
                    75
            );

            Long fileId =
                    filePersistenceService.saveAndComplete(
                            claimed,
                            token,
                            artifact
                    );

            meterRegistry.counter(
                    "campus_ai_ops_export_success_total",
                    "format", claimed.getFormat(),
                    "source", safeSource(source)
            ).increment();

            return OpsAiExportConsumeResult.builder()
                    .jobId(claimed.getId())
                    .jobNo(claimed.getJobNo())
                    .success(true)
                    .skipped(false)
                    .fileId(fileId)
                    .message("运营AI导出完成")
                    .build();

        } catch (Exception exception) {
            markFailed(
                    claimed,
                    token,
                    exception
            );

            meterRegistry.counter(
                    "campus_ai_ops_export_fail_total",
                    "format", claimed.getFormat(),
                    "source", safeSource(source)
            ).increment();

            return OpsAiExportConsumeResult.builder()
                    .jobId(claimed.getId())
                    .jobNo(claimed.getJobNo())
                    .success(false)
                    .skipped(false)
                    .message(safeError(
                            exception.getMessage()
                    ))
                    .build();
        } finally {
            meterRegistry.timer(
                    "campus_ai_ops_export_duration",
                    "format", claimed.getFormat()
            ).record(
                    System.nanoTime() - started,
                    TimeUnit.NANOSECONDS
            );
        }
    }

    private AiOpsExportJob claim(
            Long jobId,
            String token
    ) {
        if (jobId == null || jobId <= 0) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expireTime =
                now.plusSeconds(
                        Math.max(
                                60,
                                properties.getProcessingLeaseSeconds()
                        )
                );

        int rows = exportJobMapper.claim(
                jobId,
                token,
                expireTime,
                0L,
                now
        );

        if (rows != 1) {
            return null;
        }

        AiOpsExportJob job =
                exportJobMapper.selectById(jobId);

        if (job == null
                || !token.equals(
                job.getProcessingToken())) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_CONCURRENT_CHANGED
            );
        }

        return job;
    }

    private void updateProgress(
            AiOpsExportJob job,
            String token,
            int progress
    ) {
        int rows = exportJobMapper.updateProgress(
                job.getId(),
                token,
                progress,
                0L,
                LocalDateTime.now()
        );
        if (rows != 1) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_CONCURRENT_CHANGED
            );
        }
    }

    private void markFailed(
            AiOpsExportJob job,
            String token,
            Exception exception
    ) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = now.plusSeconds(
                Math.max(
                        10,
                        properties.getRetryIntervalSeconds()
                )
        );

        try {
            exportJobMapper.markFailed(
                    job.getId(),
                    token,
                    errorCode(exception),
                    safeError(exception.getMessage()),
                    next,
                    0L,
                    now
            );
        } catch (Exception saveException) {
            log.error(
                    "运营AI导出失败状态保存异常，jobId={}",
                    job.getId(),
                    saveException
            );
        }
    }

    private OpsAiExportMessage parseMessage(
            MessageExt messageExt
    ) {
        if (messageExt == null
                || messageExt.getBody() == null) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_NOT_FOUND,
                    "导出消息为空"
            );
        }

        try {
            String body = new String(
                    messageExt.getBody(),
                    StandardCharsets.UTF_8
            );
            OpsAiExportMessage message =
                    objectMapper.readValue(
                            body,
                            OpsAiExportMessage.class
                    );

            if (message.getJobId() == null
                    || message.getJobId() <= 0) {
                throw new IllegalArgumentException(
                        "jobId invalid"
                );
            }
            return message;
        } catch (Exception exception) {
            throw new BusinessException(
                    OpsAiErrorCode.EXPORT_JOB_NOT_FOUND,
                    "导出消息格式不合法"
            );
        }
    }

    private String errorCode(Exception exception) {
        if (exception instanceof BusinessException) {
            return "BUSINESS_ERROR";
        }
        return "EXPORT_EXECUTE_FAILED";
    }

    private String safeError(String value) {
        if (!StringUtils.hasText(value)) {
            return "导出执行失败";
        }
        String normalized = value
                .replaceAll("[\\r\\n\\t]+", " ")
                .trim();
        return normalized.length() <= 500
                ? normalized
                : normalized.substring(0, 500);
    }

    private String safeSource(String source) {
        return StringUtils.hasText(source)
                ? source.trim()
                : "UNKNOWN";
    }
}
