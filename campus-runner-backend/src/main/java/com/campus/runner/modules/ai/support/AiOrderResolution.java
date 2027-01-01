package com.campus.runner.modules.ai.support;

import com.campus.runner.modules.ai.vo.AiOrderSlotVO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AiOrderResolution {
    private Map<String, Object> normalizedOrder;
    private List<AiOrderSlotVO> slots;
    private List<String> missingSlots;
    private String clarificationQuestion;
}
