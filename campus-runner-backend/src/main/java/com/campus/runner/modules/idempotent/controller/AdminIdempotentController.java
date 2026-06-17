package com.campus.runner.modules.idempotent.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.idempotent.dto.AdminIdempotentPageQueryDTO;
import com.campus.runner.modules.idempotent.service.AdminIdempotentService;
import com.campus.runner.modules.idempotent.vo.AdminIdempotentPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端幂等记录接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/idempotent-records")
public class AdminIdempotentController {

    private final AdminIdempotentService
            adminIdempotentService;

    /**
     * 分页查询幂等记录。
     *
     * GET /admin-api/v1/idempotent-records
     */
    @GetMapping
    public Result<PageResult<AdminIdempotentPageVO>>
    pageIdempotentRecords(
            @Valid AdminIdempotentPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .IDEMPOTENT_RECORD_LIST
        );

        return Result.success(
                adminIdempotentService
                        .pageIdempotentRecords(queryDTO)
        );
    }
}