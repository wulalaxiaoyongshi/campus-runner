package com.campus.runner.modules.ai.service;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.modules.ai.dto.OpsAiExportRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryFeedbackRequest;
import com.campus.runner.modules.ai.dto.OpsAiQueryHistoryPageQueryDTO;
import com.campus.runner.modules.ai.dto.OpsAiQueryRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionCreateRequest;
import com.campus.runner.modules.ai.dto.OpsAiSessionPageQueryDTO;
import com.campus.runner.modules.ai.vo.AsyncJobSummaryVO;
import com.campus.runner.modules.ai.vo.MetricDefinitionVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryHistoryVO;
import com.campus.runner.modules.ai.vo.OpsAiQueryResultVO;
import com.campus.runner.modules.ai.vo.OpsAiSessionVO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

public interface AdminAiOperationsService {

    List<MetricDefinitionVO> listMetricCatalog();

    OpsAiSessionVO createSession(OpsAiSessionCreateRequest request);

    PageResult<OpsAiSessionVO> pageSessions(OpsAiSessionPageQueryDTO query);

    OpsAiSessionVO getSession(Long sessionId);

    OpsAiQueryResultVO query(Long sessionId, String idempotencyKey, OpsAiQueryRequest request);

    SseEmitter streamQuery(Long sessionId, String idempotencyKey, OpsAiQueryRequest request);

    PageResult<OpsAiQueryHistoryVO> pageQueryHistory(OpsAiQueryHistoryPageQueryDTO query);

    OpsAiQueryResultVO getQueryResult(Long queryId);

    AsyncJobSummaryVO exportQuery(Long queryId, String idempotencyKey, OpsAiExportRequest request);

    Boolean feedback(Long queryId, OpsAiQueryFeedbackRequest request);
}
