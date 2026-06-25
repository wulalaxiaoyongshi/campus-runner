package com.campus.runner.modules.review.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 信用流水分页查询 DTO。
 *
 * App 端查询本人信用流水；
 * 管理端分页查询全部信用流水。
 */
@Data
public class CreditRecordPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private Long userId;

    private Integer subjectRole;

    private String ruleCode;

    private Integer changeType;

    private String bizType;

    private Long bizId;

    private String bizNo;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}