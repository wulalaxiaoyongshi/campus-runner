package com.campus.runner.modules.ai.service;

import com.campus.runner.modules.ai.dto.AiComplaintAnalysisFeedbackRequest;
import com.campus.runner.modules.ai.dto.AiRequestIdBody;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;

public interface AdminAiComplaintAnalysisService {
    AiComplaintAnalysisVO generate(Long complaintId, AiRequestIdBody request);
    AiComplaintAnalysisVO getLatest(Long complaintId);
    AiComplaintAnalysisVO regenerate(Long complaintId, AiRequestIdBody request);
    Boolean feedback(Long analysisId, AiComplaintAnalysisFeedbackRequest request);
}
