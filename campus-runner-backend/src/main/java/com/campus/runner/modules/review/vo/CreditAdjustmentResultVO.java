package com.campus.runner.modules.review.vo;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理员人工调整信用分结果 VO。
 */
@Data
@Builder
public class CreditAdjustmentResultVO {

    private Long userId;

    private Integer beforeScore;

    private Integer changeScore;

    private Integer afterScore;

    private String beforeLevelCode;

    private String afterLevelCode;

    private String recordNo;

    private LocalDateTime operationTime;

    private String message;
}