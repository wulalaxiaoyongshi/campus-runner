package com.campus.runner.modules.review.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.review.dto.ReviewAppealRequest;
import com.campus.runner.modules.review.dto.ReviewCreateRequest;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.service.AppReviewService;
import com.campus.runner.modules.review.vo.ReviewAppealVO;
import com.campus.runner.modules.review.vo.ReviewPageVO;
import com.campus.runner.modules.review.vo.ReviewStatusVO;
import com.campus.runner.modules.review.vo.ReviewVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端评价接口。
 *
 * P03 第五批：
 * 1. 查询订单评价状态
 * 2. 提交订单评价
 * 3. 查询我发出的评价
 * 4. 查询我收到的评价
 * 5. 查询跑腿员公开评价
 * 6. 发起评价申诉
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1")
public class AppReviewController {

    private final AppReviewService appReviewService;

    /**
     * 查询订单评价状态。
     *
     * GET /app-api/v1/orders/{orderId}/review-status
     */
    @GetMapping("/orders/{orderId}/review-status")
    public Result<ReviewStatusVO> getOrderReviewStatus(
            @PathVariable Long orderId) {

        return Result.success(
                appReviewService.getOrderReviewStatus(
                        orderId
                )
        );
    }

    /**
     * 提交订单评价。
     *
     * POST /app-api/v1/orders/{orderId}/reviews
     */
    @PostMapping("/orders/{orderId}/reviews")
    public Result<ReviewVO> createOrderReview(
            @PathVariable Long orderId,
            @Valid @RequestBody
            ReviewCreateRequest request) {

        return Result.success(
                appReviewService.createOrderReview(
                        orderId,
                        request
                )
        );
    }

    /**
     * 查询我发出的评价。
     *
     * GET /app-api/v1/reviews/given
     */
    @GetMapping("/reviews/given")
    public Result<PageResult<ReviewPageVO>> pageGivenReviews(
            ReviewPageQueryDTO queryDTO) {

        return Result.success(
                appReviewService.pageGivenReviews(
                        queryDTO
                )
        );
    }

    /**
     * 查询我收到的评价。
     *
     * GET /app-api/v1/reviews/received
     */
    @GetMapping("/reviews/received")
    public Result<PageResult<ReviewPageVO>> pageReceivedReviews(
            ReviewPageQueryDTO queryDTO) {

        return Result.success(
                appReviewService.pageReceivedReviews(
                        queryDTO
                )
        );
    }

    /**
     * 查询跑腿员公开评价。
     *
     * GET /app-api/v1/runners/{runnerId}/reviews
     *
     * 注意：
     * runnerId 当前按 sys_user.id / CampusOrder.runnerId 理解。
     */
    @GetMapping("/runners/{runnerId}/reviews")
    public Result<PageResult<ReviewPageVO>> pageRunnerPublicReviews(
            @PathVariable Long runnerId,
            ReviewPageQueryDTO queryDTO) {

        return Result.success(
                appReviewService.pageRunnerPublicReviews(
                        runnerId,
                        queryDTO
                )
        );
    }

    /**
     * 发起评价申诉。
     *
     * POST /app-api/v1/reviews/{reviewId}/appeals
     */
    @PostMapping("/reviews/{reviewId}/appeals")
    public Result<ReviewAppealVO> createReviewAppeal(
            @PathVariable Long reviewId,
            @Valid @RequestBody
            ReviewAppealRequest request) {

        return Result.success(
                appReviewService.createReviewAppeal(
                        reviewId,
                        request
                )
        );
    }
}