package com.campus.runner.modules.review.controller;

import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.review.dto.CreditRecordPageQueryDTO;
import com.campus.runner.modules.review.service.AppCreditService;
import com.campus.runner.modules.review.vo.CreditProfileVO;
import com.campus.runner.modules.review.vo.CreditRecordVO;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * App 端信用档案接口。
 *
 * P03 第四批接口：
 * 1. GET /app-api/v1/credit/me
 * 2. GET /app-api/v1/credit/me/records
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/app-api/v1/credit")
public class AppCreditController {

    private final AppCreditService appCreditService;

    /**
     * 查询我的信用档案。
     *
     * GET /app-api/v1/credit/me
     */
    @GetMapping("/me")
    public Result<CreditProfileVO> getMyCreditProfile() {

        return Result.success(
                appCreditService.getMyCreditProfile()
        );
    }

    /**
     * 分页查询我的信用流水。
     *
     * GET /app-api/v1/credit/me/records
     *
     * 查询参数：
     * - pageNo
     * - pageSize
     * - subjectRole
     * - ruleCode
     * - changeType
     * - bizType
     * - bizId
     * - bizNo
     * - beginTime
     * - endTime
     */
    @GetMapping("/me/records")
    public Result<PageResult<CreditRecordVO>> pageMyCreditRecords(
            CreditRecordPageQueryDTO queryDTO) {

        return Result.success(
                appCreditService.pageMyCreditRecords(
                        queryDTO
                )
        );
    }
}