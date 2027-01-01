package com.campus.runner.modules.admin.mapper;

import com.campus.runner.modules.admin.port.ai.OpsAdminAuditCommand;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OpsAdminOperationLogWriteMapper {

    @Insert("""
        INSERT INTO admin_operation_log
        (
            school_id, campus_id,
            admin_id, admin_username,
            module_name, operation_type,
            biz_id, biz_no,
            request_method, request_uri, request_ip,
            request_param, response_result,
            success_flag, error_msg, trace_id,
            operation_time,
            create_user, update_user, deleted
        )
        VALUES
        (
            #{c.schoolId}, #{c.campusId},
            #{c.adminId}, #{c.adminUsername},
            #{c.moduleName}, #{c.operationType},
            #{c.bizId}, #{c.bizNo},
            #{c.requestMethod}, #{c.requestUri}, #{c.requestIp},
            #{c.requestParam}, #{c.responseResult},
            #{c.successFlag}, #{c.errorMessage}, #{c.traceId},
            #{c.operationTime},
            #{c.adminId}, #{c.adminId}, 0
        )
        """)
    int insert(@Param("c") OpsAdminAuditCommand command);
}
