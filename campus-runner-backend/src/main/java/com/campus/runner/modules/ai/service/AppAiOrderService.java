package com.campus.runner.modules.ai.service;

import com.campus.runner.modules.ai.dto.AiOrderClarifyRequest;
import com.campus.runner.modules.ai.dto.AiOrderConfirmRequest;
import com.campus.runner.modules.ai.dto.AiOrderDraftParseRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.vo.AiOrderDraftVO;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;

public interface AppAiOrderService {

    AiOrderDraftVO parse(
            String idempotencyKey,
            AiOrderDraftParseRequest request
    );

    AiOrderDraftVO getDraft(Long draftId);

    AiOrderDraftVO clarify(
            Long draftId,
            String idempotencyKey,
            AiOrderClarifyRequest request
    );

    PriceQuoteVO quote(
            Long draftId,
            String idempotencyKey,
            AiRequestIdBody request
    );

    OrderCreateVO confirm(
            Long draftId,
            String idempotencyKey,
            AiOrderConfirmRequest request
    );

    Boolean delete(Long draftId);
}
