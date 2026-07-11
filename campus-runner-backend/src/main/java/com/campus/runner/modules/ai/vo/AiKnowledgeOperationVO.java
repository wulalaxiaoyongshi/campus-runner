package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * P12 知识库通用操作结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeOperationVO {

    private Long documentId;

    private String documentNo;

    private Long versionId;

    private Long indexJobId;

    private String indexJobNo;

    private Integer status;

    private String statusName;

    private Long operatorId;

    private LocalDateTime operationTime;

    private String operationDesc;
}