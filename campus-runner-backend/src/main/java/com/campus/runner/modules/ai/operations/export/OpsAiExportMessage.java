package com.campus.runner.modules.ai.operations.export;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiExportMessage {

    private Long jobId;

    private String jobNo;

    private Long queryId;

    private Long adminId;

    private Long schoolId;

    private Long campusId;

    private String requestId;

    private String format;

    private Boolean includeChart;

    private String traceId;

    private LocalDateTime createdAt;
}
