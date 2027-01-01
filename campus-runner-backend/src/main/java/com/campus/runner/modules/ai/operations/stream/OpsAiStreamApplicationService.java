package com.campus.runner.modules.ai.operations.stream;

import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;
import com.campus.runner.modules.ai.operations.application.OpsAiQueryApplicationService;
import com.campus.runner.modules.ai.operations.context.OpsAdminContext;
import com.campus.runner.modules.ai.operations.context.OpsAdminContextService;
import com.campus.runner.modules.ai.operations.model.OpsAiExecutionListener;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadata;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestMetadataFactory;
import com.campus.runner.modules.ai.operations.support.OpsAiRequestValidator;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * P16 SSE 真实应用入口。
 *
 * <p>管理员上下文和请求元数据必须在 HTTP 请求线程中捕获，
 * 不能等进入异步线程后再读取 Sa-Token 上下文。</p>
 */
@Service
@RequiredArgsConstructor
public class OpsAiStreamApplicationService {

    private final OpsAiStreamCoordinator coordinator;

    private final OpsAdminContextService
            adminContextService;

    private final OpsAiRequestMetadataFactory
            metadataFactory;

    private final OpsAiRequestValidator
            requestValidator;

    private final OpsAiQueryApplicationService
            queryApplicationService;

    public SseEmitter streamQuery(
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request
    ) {
        if (request == null) {
            throw new IllegalArgumentException(
                    "request不能为空"
            );
        }

        String requestId =
                requestValidator.requireMatchingRequestId(
                        idempotencyKey,
                        request.getRequestId()
                );

        request.setRequestId(requestId);

        /*
         * 必须在 Controller 请求线程中捕获。
         * 后台线程中不保证仍能读取当前 Sa-Token 登录上下文。
         */
        OpsAdminContext admin =
                adminContextService.current();

        OpsAiRequestMetadata metadata =
                metadataFactory.capture();

        String streamKey =
                "OPS_AI_STREAM:"
                        + admin.adminId()
                        + ":"
                        + sessionId
                        + ":"
                        + requestId;

        return coordinator.start(
                streamKey,
                (publisher, cancellationToken) -> {
                    OpsAiExecutionListener listener =
                            new OpsAiSseExecutionListener(
                                    publisher
                            );

                    OpsAiQueryResultVO result =
                            queryApplicationService
                                    .executeWithContext(
                                            admin,
                                            metadata,
                                            sessionId,
                                            requestId,
                                            request,
                                            true,
                                            listener
                                    );

                    /*
                     * 客户端仍在线时发送最终 done。
                     * 客户端已经断开时，查询结果仍已完成并写入 MySQL。
                     */
                    if (!publisher.isCancelled()) {
                        publisher.done(result);
                    }
                }
        );
    }
}
