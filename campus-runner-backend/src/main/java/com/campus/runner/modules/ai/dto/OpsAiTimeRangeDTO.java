package com.campus.runner.modules.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OpsAiTimeRangeDTO {

    private LocalDateTime startTime;

    private LocalDateTime endTime;
}
