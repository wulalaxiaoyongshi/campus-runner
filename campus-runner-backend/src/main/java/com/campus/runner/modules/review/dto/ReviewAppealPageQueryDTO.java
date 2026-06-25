package com.campus.runner.modules.review.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 评价申诉分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/review-appeals
 */
@Data
public class ReviewAppealPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private String appealNo;

    private Long reviewId;

    private String orderNo;

    private Long appellantId;

    private Integer appellantRole;

    private Integer reasonType;

    private Integer appealStatus;

    private Integer decision;

    private Long handlerAdminId;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}