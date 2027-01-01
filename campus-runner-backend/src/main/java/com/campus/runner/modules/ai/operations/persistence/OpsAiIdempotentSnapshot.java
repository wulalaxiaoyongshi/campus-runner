package com.campus.runner.modules.ai.operations.persistence;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class OpsAiIdempotentSnapshot {

    private Long id;
    private String idempotentKey;
    private Integer bizType;
    private Long bizId;
    private String bizNo;
    private String requestHash;
    private String responseBody;
    private Integer processStatus;
    private LocalDateTime expireTime;
}
