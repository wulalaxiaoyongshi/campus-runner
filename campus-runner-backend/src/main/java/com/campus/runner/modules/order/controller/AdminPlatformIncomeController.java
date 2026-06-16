package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminPlatformIncomePageQueryDTO;
import com.campus.runner.modules.order.service.AdminPlatformIncomeService;
import com.campus.runner.modules.order.vo.AdminPlatformIncomePageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端平台收入流水接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/platform-incomes")
public class AdminPlatformIncomeController {

    private final AdminPlatformIncomeService adminPlatformIncomeService;

    /**
     * 分页查询平台收入流水。
     *
     * GET /admin-api/v1/platform-incomes
     */
    @GetMapping
    public Result<PageResult<AdminPlatformIncomePageVO>>
    pagePlatformIncomes(
            @Valid AdminPlatformIncomePageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.PLATFORM_INCOME_LIST
        );

        return Result.success(
                adminPlatformIncomeService
                        .pagePlatformIncomes(queryDTO)
        );
    }
}