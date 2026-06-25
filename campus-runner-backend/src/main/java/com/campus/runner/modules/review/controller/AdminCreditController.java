package com.campus.runner.modules.review.controller;

import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.review.dto.CreditAdjustmentRequest;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.dto.CreditRuleUpdateRequest;
import com.campus.runner.modules.review.service.AdminCreditService;
import com.campus.runner.modules.review.vo.CreditAdjustmentResultVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;
import com.campus.runner.modules.review.vo.CreditRuleVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 后台信用管理接口。
 *
 * P03 第六批：
 * 1. 查询信用规则
 * 2. 修改信用规则
 * 3. 查询信用流水
 * 4. 人工调整信用分
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1")
public class AdminCreditController {

    private final AdminCreditService adminCreditService;

    /**
     * 查询信用规则。
     *
     * GET /admin-api/v1/credit/rules
     */
    @GetMapping("/credit/rules")
    public Result<List<CreditRuleVO>> listCreditRules() {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .CREDIT_RULE_QUERY
        );

        return Result.success(
                adminCreditService.listCreditRules()
        );
    }

    /**
     * 修改信用规则。
     *
     * PUT /admin-api/v1/credit/rules/{ruleCode}
     */
    @PutMapping("/credit/rules/{ruleCode}")
    public Result<CreditRuleVO> updateCreditRule(
            @PathVariable String ruleCode,
            @Valid @RequestBody
            CreditRuleUpdateRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .CREDIT_RULE_UPDATE
        );

        return Result.success(
                adminCreditService.updateCreditRule(
                        ruleCode,
                        request
                )
        );
    }

    /**
     * 分页查询信用流水。
     *
     * GET /admin-api/v1/credit/records
     */
    @GetMapping("/credit/records")
    public Result<PageResult<CreditRecordVO>> pageCreditRecords(
            CreditRecordPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .CREDIT_RECORD_QUERY
        );

        return Result.success(
                adminCreditService.pageCreditRecords(
                        queryDTO
                )
        );
    }

    /**
     * 管理员人工调整信用分。
     *
     * POST /admin-api/v1/credit/adjustments
     */
    @PostMapping("/credit/adjustments")
    public Result<CreditAdjustmentResultVO> adjustCredit(
            @Valid @RequestBody
            CreditAdjustmentRequest request) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin
                        .CREDIT_ADJUST
        );

        return Result.success(
                adminCreditService.adjustCredit(
                        request
                )
        );
    }
}