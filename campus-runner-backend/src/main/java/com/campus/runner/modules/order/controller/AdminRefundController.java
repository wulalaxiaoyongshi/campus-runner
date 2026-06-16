package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminRefundPageQueryDTO;
import com.campus.runner.modules.order.service.AdminRefundService;
import com.campus.runner.modules.order.vo.AdminRefundPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端退款流水接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/refund-records")
public class AdminRefundController {

    private final AdminRefundService adminRefundService;

    /**
     * 分页查询退款流水。
     *
     * GET /admin-api/v1/refund-records
     */
    @GetMapping
    public Result<PageResult<AdminRefundPageVO>> pageRefunds(
            @Valid AdminRefundPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.REFUND_LIST
        );

        return Result.success(
                adminRefundService.pageRefunds(queryDTO)
        );
    }
}