package com.campus.runner.modules.ai.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsMetricQueryCommand {

    private String metricCode;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Long schoolId;
    private Long campusId;
}
