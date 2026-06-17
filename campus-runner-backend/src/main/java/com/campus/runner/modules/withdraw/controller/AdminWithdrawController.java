package com.campus.runner.modules.withdraw.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.withdraw.dto.AdminWithdrawPageQueryDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawApproveDTO;
import com.campus.runner.modules.withdraw.dto.WithdrawRejectDTO;
import com.campus.runner.modules.withdraw.service.AdminWithdrawService;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawDetailVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawOperationVO;
import com.campus.runner.modules.withdraw.vo.AdminWithdrawPageVO;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 管理端提现审核接口。
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/withdraws")
public class AdminWithdrawController {

    private final AdminWithdrawService adminWithdrawService;

    /**
     * 分页查询提现申请。
     */
    @GetMapping
    public Result<PageResult<AdminWithdrawPageVO>>
    pageWithdraws(
            @Valid AdminWithdrawPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.WITHDRAW_LIST
        );

        return Result.success(
                adminWithdrawService.pageWithdraws(
                        queryDTO
                )
        );
    }

    /**
     * 查询提现详情。
     */
    @GetMapping("/{withdrawId}")
    public Result<AdminWithdrawDetailVO>
    getWithdrawDetail(
            @PathVariable
            @Positive(message = "提现ID必须大于0")
            Long withdrawId) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.WITHDRAW_DETAIL
        );

        return Result.success(
                adminWithdrawService.getWithdrawDetail(
                        withdrawId
                )
        );
    }

    /**
     * 审核通过提现。
     *
     * 第一版含义：
     * 确认已经完成线下打款。
     */
    @PostMapping("/{withdrawId}/approve")
    public Result<AdminWithdrawOperationVO>
    approveWithdraw(
            @PathVariable
            @Positive(message = "提现ID必须大于0")
            Long withdrawId,
            @Valid @RequestBody
            WithdrawApproveDTO approveDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.WITHDRAW_AUDIT
        );

        return Result.success(
                adminWithdrawService.approveWithdraw(
                        withdrawId,
                        approveDTO
                )
        );
    }

    /**
     * 审核拒绝提现。
     */
    @PostMapping("/{withdrawId}/reject")
    public Result<AdminWithdrawOperationVO>
    rejectWithdraw(
            @PathVariable
            @Positive(message = "提现ID必须大于0")
            Long withdrawId,
            @Valid @RequestBody
            WithdrawRejectDTO rejectDTO) {

        StpKit.ADMIN.checkLogin();

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.WITHDRAW_AUDIT
        );

        return Result.success(
                adminWithdrawService.rejectWithdraw(
                        withdrawId,
                        rejectDTO
                )
        );
    }
}