package com.campus.runner.modules.review.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.review.dto.ReviewAppealHandleRequest;
import com.campus.runner.modules.review.dto.ReviewAppealPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewPageQueryDTO;
import com.campus.runner.modules.review.dto.ReviewVisibilityUpdateRequest;
import com.campus.runner.modules.review.vo.ReviewAppealVO;
import com.campus.runner.modules.review.vo.ReviewOperationResultVO;
import com.campus.runner.modules.review.vo.ReviewPageVO;
import com.campus.runner.modules.review.vo.ReviewVO;

/**
 * 后台评价管理服务。
 *
 * P03 第七批接口：
 * 1. 分页查询评价
 * 2. 查询评价详情
 * 3. 修改评价可见性
 * 4. 分页查询评价申诉
 * 5. 处理评价申诉
 */
public interface AdminReviewService {

    /**
     * 分页查询评价。
     */
    PageResult<ReviewPageVO> pageReviews(
            ReviewPageQueryDTO queryDTO
    );

    /**
     * 查询评价详情。
     */
    ReviewVO getReviewDetail(
            Long reviewId
    );

    /**
     * 修改评价可见性。
     */
    ReviewOperationResultVO updateReviewVisibility(
            Long reviewId,
            ReviewVisibilityUpdateRequest request
    );

    /**
     * 分页查询评价申诉。
     */
    PageResult<ReviewAppealVO> pageReviewAppeals(
            ReviewAppealPageQueryDTO queryDTO
    );

    /**
     * 处理评价申诉。
     */
    ReviewAppealVO handleReviewAppeal(
            Long appealId,
            ReviewAppealHandleRequest request
    );
}