package com.campus.runner.modules.wallet.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.wallet.dto.AppWalletFlowPageQueryDTO;
import com.campus.runner.modules.wallet.service.AppWalletService;
import com.campus.runner.modules.wallet.vo.AppWalletFlowVO;
import com.campus.runner.modules.wallet.vo.AppWalletVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序钱包接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/wallet")
public class AppWalletController {

    private final AppWalletService appWalletService;

    /**
     * 查询当前用户钱包。
     *
     * GET /app-api/v1/wallet
     */
    @GetMapping
    public Result<AppWalletVO> getMyWallet() {

        return Result.success(
                appWalletService.getMyWallet()
        );
    }

    /**
     * 分页查询当前用户钱包流水。
     *
     * GET /app-api/v1/wallet/flows
     */
    @GetMapping("/flows")
    public Result<PageResult<AppWalletFlowVO>>
    pageMyWalletFlows(
            @Valid AppWalletFlowPageQueryDTO queryDTO) {

        return Result.success(
                appWalletService.pageMyWalletFlows(
                        queryDTO
                )
        );
    }
}