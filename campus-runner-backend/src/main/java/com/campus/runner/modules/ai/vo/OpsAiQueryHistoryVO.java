package com.campus.runner.modules.ai.vo;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiQueryHistoryVO {

    private Long queryId;
    private Long sessionId;
    private String question;
    private String answerPreview;
    private String status;
    private Long latencyMs;
    private LocalDateTime createTime;

    /**
     * 兼容旧 Service，OpenAPI 不返回。
     */
    @JsonIgnore
    private String statusName;
}
