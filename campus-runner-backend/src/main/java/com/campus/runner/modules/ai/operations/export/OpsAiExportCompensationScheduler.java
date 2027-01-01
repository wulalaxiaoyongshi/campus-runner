package com.campus.runner.modules.ai.operations.export;

import com.campus.runner.modules.ai.mapper.AiOpsExportJobMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 补偿处理：
 * 1. Outbox 已发布但消费者暂时失败；
 * 2. 服务宕机留下过期 PROCESSING 租约；
 * 3. 业务失败后按 next_retry_time 重试。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.ai.operations.export",
        name = "compensation-enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class OpsAiExportCompensationScheduler {

    private final AiOpsExportJobMapper exportJobMapper;
    private final OpsAiExportConsumeService consumeService;
    private final OpsAiExportProperties properties;

    @Scheduled(
            fixedDelayString =
                    "${campus-runner.ai.operations.export.compensation-fixed-delay-ms:30000}"
    )
    public void compensate() {
        int limit = Math.max(
                1,
                Math.min(
                        properties.getCompensationBatchSize(),
                        100
                )
        );

        List<Long> jobIds =
                exportJobMapper.selectDueJobIds(
                        LocalDateTime.now(),
                        limit
                );

        for (Long jobId : jobIds) {
            try {
                OpsAiExportConsumeResult result =
                        consumeService.processJob(
                                jobId,
                                "COMPENSATION"
                        );

                if (!result.success()
                        && !result.skipped()) {
                    log.warn(
                            "运营AI导出补偿未成功，jobId={}, message={}",
                            jobId,
                            result.message()
                    );
                }
            } catch (Exception exception) {
                log.error(
                        "运营AI导出补偿异常，jobId={}",
                        jobId,
                        exception
                );
            }
        }
    }
}
