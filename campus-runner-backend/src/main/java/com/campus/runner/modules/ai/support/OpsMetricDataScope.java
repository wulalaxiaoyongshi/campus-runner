package com.campus.runner.modules.ai.support;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class OpsMetricDataScope {

    private Long schoolId;

    private Long campusId;
}
