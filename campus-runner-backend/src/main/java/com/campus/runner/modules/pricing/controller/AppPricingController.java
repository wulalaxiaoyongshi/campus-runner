package com.campus.runner.modules.pricing.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.pricing.dto.PriceQuoteCreateDTO;
import com.campus.runner.modules.pricing.dto.PriceQuoteRefreshDTO;
import com.campus.runner.modules.pricing.service.AppPricingService;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序端智能定价接口。
 *
 * 对应 P06 AppPricing 3 个接口：
 * 1. 创建订单价格报价
 * 2. 查询价格报价
 * 3. 刷新价格报价
 *
 * 业务本质：
 * 用户下单前，先让后端根据分类、地点、距离、重量、时间等信息算出一个可信报价。
 *
 * 注意：
 * 1. 前端不能自己决定订单金额。
 * 2. 创建订单时后面要绑定 priceQuoteId。
 * 3. 报价有有效期，过期后不能用于下单。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/pricing")
public class AppPricingController {

    private final AppPricingService appPricingService;

    /**
     * P06-08 创建订单价格报价。
     *
     * POST /app-api/v1/pricing/quotes
     *
     * 业务流程：
     * 1. 用户在小程序填写下单信息。
     * 2. 前端把分类、取件地点、送达地点、重量、期望送达时间传给后端。
     * 3. 后端查询定价规则并计算价格。
     * 4. 后端保存 price_quote 和 price_quote_component。
     * 5. 返回 quoteId、totalAmount、components 给前端。
     *
     * 企业级重点：
     * 1. requestId 必填，用于防止用户重复点击。
     * 2. 金额由后端计算，不能信任前端金额。
     */
    @PostMapping("/quotes")
    public Result<PriceQuoteVO> createPriceQuote(
            @Valid @RequestBody PriceQuoteCreateDTO createDTO) {

        StpKit.APP.checkLogin();

        return Result.success(
                appPricingService.createPriceQuote(createDTO)
        );
    }

    /**
     * P06-09 查询价格报价。
     *
     * GET /app-api/v1/pricing/quotes/{quoteId}
     *
     * 业务流程：
     * 1. 用户进入确认下单页。
     * 2. 前端根据 quoteId 查询报价详情。
     * 3. 后端校验报价是否属于当前用户。
     * 4. 返回报价金额、报价状态、过期时间和价格明细。
     */
    @GetMapping("/quotes/{quoteId}")
    public Result<PriceQuoteVO> getPriceQuote(
            @PathVariable
            @Positive(message = "报价ID必须大于0")
            Long quoteId) {

        StpKit.APP.checkLogin();

        return Result.success(
                appPricingService.getPriceQuote(quoteId)
        );
    }

    /**
     * P06-10 刷新价格报价。
     *
     * POST /app-api/v1/pricing/quotes/{quoteId}/refresh
     *
     * 业务流程：
     * 1. 用户停留确认页太久，原报价快过期或已经过期。
     * 2. 前端请求刷新报价。
     * 3. 后端根据原报价的分类、地点、重量重新计算价格。
     * 4. 后端新建一条 price_quote。
     * 5. 返回新的 quoteId 和新价格。
     *
     * 为什么不是直接修改原报价：
     * 1. 原报价可能已经展示给用户。
     * 2. 历史价格要可追踪。
     * 3. 新旧报价都保留，方便排查价格变化。
     */
    @PostMapping("/quotes/{quoteId}/refresh")
    public Result<PriceQuoteVO> refreshPriceQuote(
            @PathVariable
            @Positive(message = "报价ID必须大于0")
            Long quoteId,
            @Valid @RequestBody PriceQuoteRefreshDTO refreshDTO) {

        StpKit.APP.checkLogin();

        return Result.success(
                appPricingService.refreshPriceQuote(
                        quoteId,
                        refreshDTO
                )
        );
    }
}