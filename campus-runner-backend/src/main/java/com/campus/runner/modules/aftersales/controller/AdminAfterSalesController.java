package com.campus.runner.modules.aftersales.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.aftersales.dto.AfterSalesAssignRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesCasePageQueryDTO;
import com.campus.runner.modules.aftersales.dto.AfterSalesCloseRequest;
import com.campus.runner.modules.aftersales.dto.AfterSalesNoteRequest;
import com.campus.runner.modules.aftersales.service.AdminAfterSalesService;
import com.campus.runner.modules.aftersales.vo.AfterSalesCaseDetailVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesCasePageVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesNoteVO;
import com.campus.runner.modules.aftersales.vo.AfterSalesOperationResultVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台统一售后管理接口。
 *
 * 权限码统一从：
 * com.campus.runner.common.auth.PermissionCodeConstant
 *
 * 使用：
 * StpKit.ADMIN.checkPermission(...)
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/after-sales-cases")
public class AdminAfterSalesController {

    private final AdminAfterSalesService
            adminAfterSalesService;

    /**
     * 后台分页查询售后案件。
     *
     * GET /admin-api/v1/after-sales-cases
     */
    @GetMapping
    public Result<PageResult<AfterSalesCasePageVO>>
    pageAfterSalesCases(
            AfterSalesCasePageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AFTER_SALES_QUERY
        );

        return Result.success(
                adminAfterSalesService
                        .pageAfterSalesCases(queryDTO)
        );
    }

    /**
     * 后台查询售后案件详情。
     *
     * GET /admin-api/v1/after-sales-cases/{caseId}
     */
    @GetMapping("/{caseId}")
    public Result<AfterSalesCaseDetailVO>
    getAfterSalesCaseDetail(
            @PathVariable Long caseId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AFTER_SALES_QUERY
        );

        return Result.success(
                adminAfterSalesService
                        .getAfterSalesCaseDetail(caseId)
        );
    }

    /**
     * 分派售后案件。
     *
     * POST /admin-api/v1/after-sales-cases/{caseId}/assign
     */
    @PostMapping("/{caseId}/assign")
    public Result<AfterSalesOperationResultVO>
    assignAfterSalesCase(
            @PathVariable Long caseId,
            @Valid @RequestBody
            AfterSalesAssignRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AFTER_SALES_ASSIGN
        );

        return Result.success(
                adminAfterSalesService
                        .assignAfterSalesCase(
                                caseId,
                                request
                        )
        );
    }

    /**
     * 添加售后备注。
     *
     * POST /admin-api/v1/after-sales-cases/{caseId}/notes
     */
    @PostMapping("/{caseId}/notes")
    public Result<AfterSalesNoteVO>
    addAfterSalesNote(
            @PathVariable Long caseId,
            @Valid @RequestBody
            AfterSalesNoteRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AFTER_SALES_HANDLE
        );

        return Result.success(
                adminAfterSalesService
                        .addAfterSalesNote(
                                caseId,
                                request
                        )
        );
    }

    /**
     * 关闭售后案件。
     *
     * POST /admin-api/v1/after-sales-cases/{caseId}/close
     */
    @PostMapping("/{caseId}/close")
    public Result<AfterSalesOperationResultVO>
    closeAfterSalesCase(
            @PathVariable Long caseId,
            @Valid @RequestBody
            AfterSalesCloseRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.AFTER_SALES_HANDLE
        );

        return Result.success(
                adminAfterSalesService
                        .closeAfterSalesCase(
                                caseId,
                                request
                        )
        );
    }
}