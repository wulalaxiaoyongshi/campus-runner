package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsAiDataSeriesVO {

    private String name;
    private Map<String, Object> dimensions;
    private List<OpsAiDataPointVO> values;
}
