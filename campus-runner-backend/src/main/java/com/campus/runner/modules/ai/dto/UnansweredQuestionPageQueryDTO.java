package com.campus.runner.modules.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class UnansweredQuestionPageQueryDTO {

    private Long pageNo = 1L;
    private Long pageSize = 10L;
    private String reason;
    private String keyword;
    private LocalDateTime beginTime;
    private LocalDateTime endTime;
}
