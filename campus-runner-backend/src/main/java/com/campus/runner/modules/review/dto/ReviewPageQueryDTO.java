package com.campus.runner.modules.review.dto;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 评价分页查询 DTO。
 *
 * 管理端接口：
 * GET /admin-api/v1/reviews
 *
 * App 端也可以复用其中部分字段。
 */
@Data
public class ReviewPageQueryDTO {

    private Long pageNo = 1L;

    private Long pageSize = 10L;

    private String reviewNo;

    private String orderNo;

    private Long orderId;

    private Long reviewerId;

    private Integer reviewerRole;

    private Long revieweeId;

    private Integer revieweeRole;

    private Integer rating;

    private Integer visibility;

    private Integer reviewStatus;

    /**
     * 是否匿名。
     */
    private Integer anonymousFlag;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}