package com.campus.runner.modules.ai.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.ai.dto.AiOrderClarifyRequest;
import com.campus.runner.modules.ai.dto.AiOrderConfirmRequest;
import com.campus.runner.modules.ai.dto.AiOrderDraftParseRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.service.AppAiOrderService;
import com.campus.runner.modules.ai.support.AiIdempotencyKeyValidator;
import com.campus.runner.modules.ai.vo.AiOrderDraftVO;
import com.campus.runner.modules.order.vo.OrderCreateVO;
import com.campus.runner.modules.pricing.vo.PriceQuoteVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * P15 自然语言智能下单接口。
 *
 * 幂等规则：
 * 1. 请求体 requestId 必填，长度必须为 8～64 位。
 * 2. Header Idempotency-Key 可以不传。
 * 3. Header 传入时，必须与请求体 requestId 一致。
 * 4. Header 未传时，直接使用请求体 requestId。
 * 5. 最终统一使用规范化后的 requestId 执行业务幂等。
 *
 * 接口流程：
 * 1. parse：自然语言解析为智能下单草稿。
 * 2. get：查询智能下单草稿。
 * 3. clarify：补充草稿缺失信息。
 * 4. quote：根据完整草稿生成报价。
 * 5. confirm：确认草稿并创建正式订单。
 * 6. delete：删除智能下单草稿。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/ai/order-drafts")
public class AppAiOrderController {

    private final AppAiOrderService service;

    private final AiIdempotencyKeyValidator idempotencyKeyValidator;

    /**
     * 将用户输入的自然语言解析为智能下单草稿。
     *
     * Header Idempotency-Key 可不传：
     * - 未传：使用 request.requestId。
     * - 已传：必须与 request.requestId 一致。
     */
    @PostMapping("/parse")
    public Result<AiOrderDraftVO> parse(
            @RequestHeader(value = "Idempotency-Key", required = false)
            String idempotencyKey,
            @Valid
            @RequestBody
            AiOrderDraftParseRequest request) {

        authorize();

        String canonicalRequestId =
                resolveRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );

        /*
         * 把去掉前后空格后的标准 requestId 写回 DTO，
         * 保证 Controller、Service、幂等表使用同一个值。
         */
        request.setRequestId(
                canonicalRequestId
        );

        return Result.success(
                service.parse(
                        canonicalRequestId,
                        request
                )
        );
    }

    /**
     * 查询当前登录用户自己的智能下单草稿。
     *
     * GET 查询不会重复创建业务数据，因此不需要 Idempotency-Key。
     */
    @GetMapping("/{draftId}")
    public Result<AiOrderDraftVO> get(
            @PathVariable
            @Positive(message = "draftId必须大于0")
            Long draftId) {

        authorize();

        return Result.success(service.getDraft(draftId));
    }

    /**
     * 回答 AI 的澄清问题，或者覆盖允许修改的草稿槽位。
     *
     * Header Idempotency-Key 可不传：
     * - 未传：使用 request.requestId。
     * - 已传：必须与 request.requestId 一致。
     */
    @PostMapping("/{draftId}/clarify")
    public Result<AiOrderDraftVO> clarify(
            @PathVariable
            @Positive(message = "draftId必须大于0")
            Long draftId,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,
            @Valid
            @RequestBody
            AiOrderClarifyRequest request) {

        authorize();

        String canonicalRequestId =
                resolveRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );

        request.setRequestId(
                canonicalRequestId
        );

        return Result.success(
                service.clarify(
                        draftId,
                        canonicalRequestId,
                        request
                )
        );
    }

    /**
     * 根据已经补充完整的草稿生成价格报价。
     *
     * Header Idempotency-Key 可不传：
     * - 未传：使用 request.requestId。
     * - 已传：必须与 request.requestId 一致。
     */
    @PostMapping("/{draftId}/quote")
    public Result<PriceQuoteVO> quote(
            @PathVariable
            @Positive(message = "draftId必须大于0")
            Long draftId,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,
            @Valid
            @RequestBody
            AiRequestIdBody request) {

        authorize();

        String canonicalRequestId =
                resolveRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );

        request.setRequestId(
                canonicalRequestId
        );

        return Result.success(
                service.quote(
                        draftId,
                        canonicalRequestId,
                        request
                )
        );
    }

    /**
     * 确认智能下单草稿，消费报价并创建正式订单。
     *
     * Header Idempotency-Key 可不传：
     * - 未传：使用 request.requestId。
     * - 已传：必须与 request.requestId 一致。
     */
    @PostMapping("/{draftId}/confirm")
    public Result<OrderCreateVO> confirm(
            @PathVariable
            @Positive(message = "draftId必须大于0")
            Long draftId,
            @RequestHeader(
                    value = "Idempotency-Key",
                    required = false
            )
            String idempotencyKey,
            @Valid
            @RequestBody
            AiOrderConfirmRequest request) {

        authorize();

        String canonicalRequestId =
                resolveRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );

        request.setRequestId(
                canonicalRequestId
        );

        return Result.success(
                service.confirm(
                        draftId,
                        canonicalRequestId,
                        request
                )
        );
    }

    /**
     * 删除当前登录用户自己的智能下单草稿。
     *
     * DELETE 接口采用幂等删除：
     * - 草稿正常存在：执行逻辑删除。
     * - 草稿不存在：返回 true。
     * - 草稿已经删除：返回 true。
     *
     * 因此不需要额外传 Idempotency-Key。
     */
    @DeleteMapping("/{draftId}")
    public Result<Boolean> delete(
            @PathVariable
            @Positive(message = "draftId必须大于0")
            Long draftId) {

        authorize();

        return Result.success(service.delete(draftId));
    }

    /**
     * App 用户登录校验。
     *
     * App 与 Admin 使用不同的 Sa-Token 登录体系，
     * App Token 不能访问 Admin 接口，Admin Token 也不能访问 App 接口。
     */
    private void authorize() {
        StpKit.APP.checkLogin();
    }

    /**
     * 统一解析请求的业务幂等标识。
     *
     * 最终只向 Service 传递一个 canonicalRequestId，
     * 避免 Header 和请求体分别形成两个幂等体系。
     */
    private String resolveRequestId(
            String idempotencyKey,
            String requestId) {

        return idempotencyKeyValidator
                .validateAndResolve(
                        idempotencyKey,
                        requestId
                );
    }
}