package com.campus.runner.modules.ai.service;

import com.campus.runner.modules.ai.dto.AiComplaintDraftAnalyzeRequest;
import com.campus.runner.modules.ai.vo.AiComplaintAnalysisVO;

public interface AppAiComplaintService {
    AiComplaintAnalysisVO analyzeDraft(AiComplaintDraftAnalyzeRequest request);
}
