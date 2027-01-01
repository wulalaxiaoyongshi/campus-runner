package com.campus.runner.modules.order.port.ai;

import java.time.LocalDateTime;

/**
 * 投诉模块向运营AI暴露的只读指标端口。
 */
public interface OpsComplaintMetricQueryPort {

    long countComplaints(LocalDateTime startTime,
                         LocalDateTime endTime,
                         Long schoolId,
                         Long campusId);
}
