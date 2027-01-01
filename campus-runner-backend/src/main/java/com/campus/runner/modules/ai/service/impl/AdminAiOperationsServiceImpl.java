package com.campus.runner.modules.ai.service.impl;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.OpsAiExportRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryFeedbackRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryHistoryPageQueryDTO;
import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionCreateRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionPageQueryDTO;
import com.campus.runner.modules.ai.operations.application.OpsAiFeedbackApplicationService;
import com.campus.runner.modules.ai.operations.application.OpsAiQueryApplicationService;
import com.campus.runner.modules.ai.operations.application.OpsAiSessionApplicationService;
import com.campus.runner.modules.ai.operations.application.OpsMetricCatalogApplicationService;
import com.campus.runner.modules.ai.operations.export.OpsAiExportSubmissionService;
import com.campus.runner.modules.ai.operations.stream.OpsAiStreamApplicationService;
import com.campus.runner.modules.ai.service.AdminAiOperationsService;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import com.campus.runner.modules.ai.vo.MetricDefinitionVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryHistoryVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import com.campus.runner.modules.ai.vo.OpsAiSessionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/**
 * P16 运营数据 AI 助手门面实现。
 *
 * <p>本类只负责把 Controller 请求分发到对应应用服务，
 * 不直接访问 Mapper，不直接调用模型，也不拼接业务 SQL。</p>
 */
@Service
@RequiredArgsConstructor
public class AdminAiOperationsServiceImpl
        implements AdminAiOperationsService {

    private final OpsMetricCatalogApplicationService
            metricCatalogApplicationService;

    private final OpsAiSessionApplicationService
            sessionApplicationService;

    private final OpsAiQueryApplicationService
            queryApplicationService;

    private final OpsAiStreamApplicationService
            streamApplicationService;

    private final OpsAiFeedbackApplicationService
            feedbackApplicationService;

    private final OpsAiExportSubmissionService
            exportSubmissionService;

    @Override
    public List<MetricDefinitionVO> listMetricCatalog() {
        return metricCatalogApplicationService
                .listMetricCatalog();
    }

    @Override
    public OpsAiSessionVO createSession(
            OpsAiSessionCreateRequest request
    ) {
        return sessionApplicationService
                .createSession(request);
    }

    @Override
    public PageResult<OpsAiSessionVO> pageSessions(
            OpsAiSessionPageQueryDTO query
    ) {
        return sessionApplicationService
                .pageSessions(query);
    }

    @Override
    public OpsAiSessionVO getSession(Long sessionId) {
        return sessionApplicationService
                .getSession(sessionId);
    }

    @Override
    public OpsAiQueryResultVO query(
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request
    ) {
        return queryApplicationService.execute(
                sessionId,
                idempotencyKey,
                request
        );
    }

    @Override
    public SseEmitter streamQuery(
            Long sessionId,
            String idempotencyKey,
            OpsAiQueryRequest request
    ) {
        return streamApplicationService.streamQuery(
                sessionId,
                idempotencyKey,
                request
        );
    }

    @Override
    public PageResult<OpsAiQueryHistoryVO>
    pageQueryHistory(
            OpsAiQueryHistoryPageQueryDTO query
    ) {
        return queryApplicationService
                .pageHistory(query);
    }

    @Override
    public OpsAiQueryResultVO getQueryResult(
            Long queryId
    ) {
        return queryApplicationService
                .getResult(queryId);
    }

    @Override
    public AsyncJobSummaryVO exportQuery(
            Long queryId,
            String idempotencyKey,
            OpsAiExportRequest request
    ) {
        return exportSubmissionService.submit(
                queryId,
                idempotencyKey,
                request
        );
    }

    @Override
    public Boolean feedback(
            Long queryId,
            OpsAiQueryFeedbackRequest request
    ) {
        return feedbackApplicationService.feedback(
                queryId,
                request
        );
    }
}
