package com.campus.runner.modules.log.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.log.dto.AdminAuditLogPageQueryDTO;
import com.campus.runner.modules.log.service.AdminAuditLogService;
import com.campus.runner.modules.log.vo.AdminAuditLogPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端管理员操作日志接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/audit-logs")
public class AdminAuditLogController {

    private final AdminAuditLogService
            adminAuditLogService;

    /**
     * 分页查询管理员操作日志。
     *
     * GET /admin-api/v1/audit-logs
     */
    @GetMapping
    public Result<PageResult<AdminAuditLogPageVO>>
    pageAuditLogs(
            @Valid AdminAuditLogPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .AUDIT_LOG_LIST
        );

        return Result.success(
                adminAuditLogService.pageAuditLogs(
                        queryDTO
                )
        );
    }
}