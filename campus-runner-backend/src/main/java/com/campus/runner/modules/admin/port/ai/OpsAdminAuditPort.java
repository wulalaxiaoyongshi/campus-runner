package com.campus.runner.modules.admin.port.ai;

public interface OpsAdminAuditPort {

    void record(OpsAdminAuditCommand command);
}
