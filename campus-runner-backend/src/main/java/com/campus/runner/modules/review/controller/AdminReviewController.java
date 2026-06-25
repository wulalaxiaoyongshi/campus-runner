package com.campus.runner.modules.review.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.review.dto.ReviewAppealHandleRequest;
import com.campus.runner.modules.review.dto.ReviewAppealPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewVisibilityUpdateRequest;
import com.campus.runner.modules.review.service.AdminReviewService;
import com.campus.runner.modules.review.vo.ReviewAppealVO;
import com.campus.runner.modules.review.vo.ReviewOperationResultVO;
import com.campus.runner.modules.review.vo.ReviewPageVO;
import com.campus.runner.modules.review.vo.ReviewVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台评价与申诉管理接口。
 *
 * P03 第七批：
 * 1. 分页查询评价
 * 2. 查询评价详情
 * 3. 修改评价可见性
 * 4. 分页查询评价申诉
 * 5. 处理评价申诉
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1")
public class AdminReviewController {

    private final AdminReviewService adminReviewService;

    /**
     * 分页查询评价。
     *
     * GET /admin-api/v1/reviews
     */
    @GetMapping("/reviews")
    public Result<PageResult<ReviewPageVO>> pageReviews(
            ReviewPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.REVIEW_QUERY
        );

        return Result.success(
                adminReviewService.pageReviews(queryDTO)
        );
    }

    /**
     * 查询评价详情。
     *
     * GET /admin-api/v1/reviews/{reviewId}
     */
    @GetMapping("/reviews/{reviewId}")
    public Result<ReviewVO> getReviewDetail(
            @PathVariable Long reviewId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.REVIEW_QUERY
        );

        return Result.success(
                adminReviewService.getReviewDetail(
                        reviewId
                )
        );
    }

    /**
     * 修改评价可见性。
     *
     * PATCH /admin-api/v1/reviews/{reviewId}/visibility
     */
    @PatchMapping("/reviews/{reviewId}/visibility")
    public Result<ReviewOperationResultVO> updateReviewVisibility(
            @PathVariable Long reviewId,
            @Valid @RequestBody
            ReviewVisibilityUpdateRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.REVIEW_MODERATE
        );

        return Result.success(
                adminReviewService.updateReviewVisibility(
                        reviewId,
                        request
                )
        );
    }

    /**
     * 分页查询评价申诉。
     *
     * GET /admin-api/v1/review-appeals
     */
    @GetMapping("/review-appeals")
    public Result<PageResult<ReviewAppealVO>> pageReviewAppeals(
            ReviewAppealPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REVIEW_APPEAL_QUERY
        );

        return Result.success(
                adminReviewService.pageReviewAppeals(
                        queryDTO
                )
        );
    }

    /**
     * 处理评价申诉。
     *
     * POST /admin-api/v1/review-appeals/{appealId}/handle
     */
    @PostMapping("/review-appeals/{appealId}/handle")
    public Result<ReviewAppealVO> handleReviewAppeal(
            @PathVariable Long appealId,
            @Valid @RequestBody
            ReviewAppealHandleRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .REVIEW_APPEAL_HANDLE
        );

        return Result.success(
                adminReviewService.handleReviewAppeal(
                        appealId,
                        request
                )
        );
    }
}