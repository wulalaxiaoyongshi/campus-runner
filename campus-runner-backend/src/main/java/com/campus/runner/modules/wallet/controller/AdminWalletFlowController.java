package com.campus.runner.modules.wallet.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.wallet.dto.AdminWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.service.AdminWalletFlowService;
import com.campus.runner.modules.wallet.vo.AdminWalletFlowPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台钱包流水接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/wallet-flows")
public class AdminWalletFlowController {

    private final AdminWalletFlowService
            adminWalletFlowService;

    /**
     * 分页查询钱包流水。
     *
     * GET /admin-api/v1/wallet-flows
     */
    @GetMapping
    public Result<PageResult<AdminWalletFlowPageVO>>
    pageWalletFlows(
            @Valid AdminWalletFlowPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .WALLET_FLOW_LIST
        );

        return Result.success(
                adminWalletFlowService.pageWalletFlows(
                        queryDTO
                )
        );
    }
}