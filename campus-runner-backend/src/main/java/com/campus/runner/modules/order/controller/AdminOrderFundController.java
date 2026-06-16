package com.campus.runner.modules.order.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.order.dto.AdminOrderFundPageQueryDTO;
import com.campus.runner.modules.order.service.AdminOrderFundService;
import com.campus.runner.modules.order.vo.AdminOrderFundPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端订单资金记录接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/order-funds")
public class AdminOrderFundController {

    private final AdminOrderFundService adminOrderFundService;

    /**
     * 分页查询订单资金记录。
     *
     * GET /admin-api/v1/order-funds
     */
    @GetMapping
    public Result<PageResult<AdminOrderFundPageVO>> pageOrderFunds(
            @Valid AdminOrderFundPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.ORDER_FUND_LIST
        );

        return Result.success(
                adminOrderFundService.pageOrderFunds(queryDTO)
        );
    }
}