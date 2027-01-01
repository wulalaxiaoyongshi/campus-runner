package com.campus.runner.modules.admin.infrastructure.ai;

import com.campus.runner.modules.admin.mapper.OpsAdminOperationLogWriteMapper;
import com.campus.runner.modules.admin.port.ai.OpsAdminAuditCommand;
import com.campus.runner.modules.admin.port.ai.OpsAdminAuditPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OpsAdminAuditAdapter implements OpsAdminAuditPort {

    private final OpsAdminOperationLogWriteMapper mapper;

    @Override
    public void record(OpsAdminAuditCommand command) {
        mapper.insert(command);
    }
}
