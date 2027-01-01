package com.campus.runner.modules.order.infrastructure.ai;

import com.campus.runner.modules.order.mapper.OpsComplaintMetricReadMapper;
import com.campus.runner.modules.order.port.ai.OpsComplaintMetricQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

@Repository
@RequiredArgsConstructor
public class OpsComplaintMetricQueryAdapter implements OpsComplaintMetricQueryPort {

    private final OpsComplaintMetricReadMapper mapper;

    @Override
    public long countComplaints(LocalDateTime startTime,
                                LocalDateTime endTime,
                                Long schoolId,
                                Long campusId) {
        Long value = mapper.countComplaints(startTime, endTime, schoolId, campusId);
        return value == null ? 0L : value;
    }
}
