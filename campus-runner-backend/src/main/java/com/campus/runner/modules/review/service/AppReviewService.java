package com.campus.runner.modules.review.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.review.dto.ReviewAppealRequest;
import com.campus.runner.modules.review.dto.ReviewCreateRequest;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.vo.ReviewAppealVO;
import com.campus.runner.modules.review.vo.ReviewPageVO;
import com.campus.runner.modules.review.vo.ReviewStatusVO;
import com.campus.runner.modules.review.vo.ReviewVO;

/**
 * App 端评价服务。
 *
 * P03 第五批接口：
 * 1. 查询订单评价状态
 * 2. 提交订单评价
 * 3. 查询我发出的评价
 * 4. 查询我收到的评价
 * 5. 查询跑腿员公开评价
 * 6. 发起评价申诉
 */
public interface AppReviewService {

    /**
     * 查询订单评价状态。
     */
    ReviewStatusVO getOrderReviewStatus(
            Long orderId
    );

    /**
     * 提交订单评价。
     */
    ReviewVO createOrderReview(
            Long orderId,
            ReviewCreateRequest request
    );

    /**
     * 查询我发出的评价。
     */
    PageResult<ReviewPageVO> pageGivenReviews(
            ReviewPageQueryDTO queryDTO
    );

    /**
     * 查询我收到的评价。
     */
    PageResult<ReviewPageVO> pageReceivedReviews(
            ReviewPageQueryDTO queryDTO
    );

    /**
     * 查询跑腿员公开评价。
     *
     * 这里 runnerId 按 CampusOrder.runnerId / sys_user.id 理解。
     */
    PageResult<ReviewPageVO> pageRunnerPublicReviews(
            Long runnerId,
            ReviewPageQueryDTO queryDTO
    );

    /**
     * 发起评价申诉。
     */
    ReviewAppealVO createReviewAppeal(
            Long reviewId,
            ReviewAppealRequest request
    );
}