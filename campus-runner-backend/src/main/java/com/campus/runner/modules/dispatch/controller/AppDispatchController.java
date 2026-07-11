package com.campus.runner.modules.dispatch.controller;

import com.campus.runner.common.result.Result;
import com.campus.runner.modules.dispatch.dto.RunnerRecommendationFeedbackDTO;
import com.campus.runner.modules.dispatch.dto.RunnerRecommendationQueryDTO;
import com.campus.runner.modules.dispatch.service.AppDispatchService;
import com.campus.runner.modules.dispatch.vo.RecommendationFeedbackVO;
import com.campus.runner.modules.dispatch.vo.RunnerOrderRecommendationListVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序端智能订单推荐 Controller。
 *
 * 模块：P08 智能派单与订单推荐。
 *
 * 覆盖接口：
 * 1. 查询个性化订单推荐
 * 2. 反馈订单推荐行为
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/runner/order-recommendations")
public class AppDispatchController {

    private final AppDispatchService appDispatchService;

    /**
     * 查询个性化订单推荐。
     *
     * GET /app-api/v1/runner/order-recommendations
     *
     * 示例：
     * /app-api/v1/runner/order-recommendations?limit=10&refresh=false
     */
    @GetMapping
    public Result<RunnerOrderRecommendationListVO> listRecommendations(
            @Valid RunnerRecommendationQueryDTO queryDTO) {

        return Result.success(
                appDispatchService.listRecommendations(queryDTO)
        );
    }

    /**
     * 反馈订单推荐行为。
     *
     * POST /app-api/v1/runner/order-recommendations/{recommendationId}/feedback
     */
    @PostMapping("/{recommendationId}/feedback")
    public Result<RecommendationFeedbackVO> feedbackRecommendation(
            @PathVariable("recommendationId")
            @NotNull(message = "recommendationId不能为空")
            Long recommendationId,
            @Valid @RequestBody RunnerRecommendationFeedbackDTO feedbackDTO) {

        return Result.success(
                appDispatchService.feedbackRecommendation(
                        recommendationId,
                        feedbackDTO
                )
        );
    }
}