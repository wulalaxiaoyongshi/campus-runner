package com.campus.runner.modules.pricing.service;

import com.campus.runner.modules.pricing.dto.PriceQuoteCreateDTO;
import com.campus.runner.modules.pricing.dto.PriceQuoteRefreshDTO;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;

/**
 * App 端智能定价服务。
 *
 * 对应 AppPricing 3 个接口。
 */
public interface AppPricingService {

    /**
     * 创建订单价格报价。
     */
    PriceQuoteVO createPriceQuote(
            PriceQuoteCreateDTO createDTO
    );

    /**
     * 查询价格报价。
     */
    PriceQuoteVO getPriceQuote(
            Long quoteId
    );

    /**
     * 刷新价格报价。
     */
    PriceQuoteVO refreshPriceQuote(
            Long quoteId,
            PriceQuoteRefreshDTO refreshDTO
    );
}