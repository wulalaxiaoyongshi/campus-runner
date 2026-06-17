package com.campus.runner.modules.withdraw.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.withdraw.dto.AppWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApplyDTO;
import com.campus.runner.modules.withdraw.service.AppWithdrawService;
import com.campus.runner.modules.withdraw.vo.AppWithdrawVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 小程序提现接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/withdraws")
public class AppWithdrawController {

    private final AppWithdrawService appWithdrawService;

    /**
     * 查询我的提现记录。
     *
     * GET /app-api/v1/withdraws
     */
    @GetMapping
    public Result<PageResult<AppWithdrawVO>> pageMyWithdraws(
            @Valid AppWithdrawPageQueryDTO queryDTO) {

        return Result.success(
                appWithdrawService.pageMyWithdraws(
                        queryDTO
                )
        );
    }

    /**
     * 提交提现申请。
     *
     * POST /app-api/v1/withdraws
     */
    @PostMapping
    public Result<AppWithdrawVO> applyWithdraw(
            @Valid @RequestBody
            WithdrawApplyDTO applyDTO) {

        return Result.success(
                appWithdrawService.applyWithdraw(
                        applyDTO
                )
        );
    }
}