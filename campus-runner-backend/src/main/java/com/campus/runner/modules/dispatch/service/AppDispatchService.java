package com.campus.runner.modules.dispatch.service;

import com.campus.runner.modules.dispatch.dto.RunnerRecommendationFeedbackDTO;
import com.campus.runner.modules.dispatch.dto.RunnerRecommendationQueryDTO;
import com.campus.runner.modules.dispatch.vo.RecommendationFeedbackVO;
import com.campus.runner.modules.dispatch.vo.RunnerOrderRecommendationListVO;

/**
 * 小程序端智能推荐 Service。
 *
 * 覆盖 AppDispatch 2 个接口。
 */
public interface AppDispatchService {

    /**
     * 查询个性化订单推荐。
     */
    RunnerOrderRecommendationListVO listRecommendations(
            RunnerRecommendationQueryDTO queryDTO
    );

    /**
     * 反馈订单推荐行为。
     */
    RecommendationFeedbackVO feedbackRecommendation(
            Long recommendationId,
            RunnerRecommendationFeedbackDTO feedbackDTO
    );
}