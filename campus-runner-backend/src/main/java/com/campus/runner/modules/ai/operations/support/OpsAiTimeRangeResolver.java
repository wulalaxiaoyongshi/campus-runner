package com.campus.runner.modules.ai.operations.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.dto.OpsAiTimeRangeDTO;
import com.campus.runner.modules.ai.enums.OpsAiErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class OpsAiTimeRangeResolver {

    private final AiProperties aiProperties;
    private final Clock clock;

    public OpsAiQueryWindow resolve(OpsAiTimeRangeDTO input) {
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime end = input == null ? null : input.getEndTime();
        LocalDateTime start = input == null ? null : input.getStartTime();

        if (end == null) {
            end = now;
        }
        if (start == null) {
            int defaultDays = Math.max(
                    1,
                    aiProperties.getOperations()
                            .getDefaultTimeRangeDays()
            );
            start = end.minusDays(defaultDays);
        }

        if (!start.isBefore(end)) {
            throw new BusinessException(
                    OpsAiErrorCode.TIME_RANGE_INVALID
            );
        }
        if (end.isAfter(now.plusMinutes(5))) {
            throw new BusinessException(
                    OpsAiErrorCode.TIME_RANGE_INVALID,
                    "查询结束时间不能晚于当前时间"
            );
        }

        int maxDays = Math.max(
                1,
                aiProperties.getOperations().getMaxTimeRangeDays()
        );
        if (Duration.between(start, end)
                .compareTo(Duration.ofDays(maxDays)) > 0) {
            throw new BusinessException(
                    OpsAiErrorCode.TIME_RANGE_TOO_LARGE
            );
        }
        return new OpsAiQueryWindow(start, end);
    }
}
