package com.campus.runner.modules.wallet.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.wallet.dto.AdminWalletPageQueryDTO;
import com.campus.runner.modules.wallet.service.AdminWalletService;
import com.campus.runner.modules.wallet.vo.AdminWalletPageVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 后台钱包账户接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/wallets")
public class AdminWalletController {

    private final AdminWalletService adminWalletService;

    /**
     * 分页查询钱包账户。
     *
     * GET /admin-api/v1/wallets
     */
    @GetMapping
    public Result<PageResult<AdminWalletPageVO>>
    pageWallets(
            @Valid AdminWalletPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.WALLET_LIST
        );

        return Result.success(
                adminWalletService.pageWallets(
                        queryDTO
                )
        );
    }
}