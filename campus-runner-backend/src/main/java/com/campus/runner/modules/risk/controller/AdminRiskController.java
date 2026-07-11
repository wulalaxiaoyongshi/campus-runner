package com.campus.runner.modules.risk.controller;

import com.campus.runner.common.auth.PermissionCodeConstant;
import com.campus.runner.common.auth.StpKit;
import com.campus.runner.common.result.PageResult;
import com.campus.runner.common.result.Result;
import com.campus.runner.modules.risk.dto.RiskBlacklistCreateDTO;
import com.campus.runner.modules.risk.dto.RiskBlacklistPageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskBlacklistRemoveDTO;
import com.campus.runner.modules.risk.dto.RiskCaseAssignDTO;
import com.campus.runner.modules.risk.dto.RiskCaseHandleDTO;
import com.campus.runner.modules.risk.dto.RiskCasePageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskEventPageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskRuleCreateDTO;
import com.campus.runner.modules.risk.dto.RiskRuleDeleteDTO;
import com.campus.runner.modules.risk.dto.RiskRulePageQueryDTO;
import com.campus.runner.modules.risk.dto.RiskRuleUpdateDTO;
import com.campus.runner.modules.risk.dto.RiskStatisticsQueryDTO;
import com.campus.runner.modules.risk.service.AdminRiskService;
import com.campus.runner.modules.risk.vo.RiskBlacklistVO;
import com.campus.runner.modules.risk.vo.RiskCaseDetailVO;
import com.campus.runner.modules.risk.vo.RiskCaseVO;
import com.campus.runner.modules.risk.vo.RiskEventVO;
import com.campus.runner.modules.risk.vo.RiskOperationVO;
import com.campus.runner.modules.risk.vo.RiskRuleVO;
import com.campus.runner.modules.risk.vo.RiskStatisticsVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * P09 后台异常交易与风控 Controller。
 *
 * 后台共 14 个接口：
 * 1. 分页查询风险名单
 * 2. 新增风险名单
 * 3. 移除风险名单
 *
 * 4. 分页查询风控案件
 * 5. 查询风控案件详情
 * 6. 分派风控案件
 * 7. 处理风控案件
 *
 * 8. 分页查询风险事件
 * 9. 查询风险事件详情
 *
 * 10. 分页查询风控规则
 * 11. 新增风控规则
 * 12. 修改风控规则
 * 13. 删除未启用风控规则
 *
 * 14. 查询风控统计
 */
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin-api/v1/risk")
public class AdminRiskController {

    private final AdminRiskService adminRiskService;

    // =========================================================
    // 1. 风险名单
    // =========================================================

    /**
     * 分页查询风险名单。
     *
     * GET /admin-api/v1/risk/blacklists
     */
    @GetMapping("/blacklists")
    public Result<PageResult<RiskBlacklistVO>> pageBlacklists(
            @Valid @ModelAttribute RiskBlacklistPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_BLACKLIST_QUERY
        );

        return Result.success(
                adminRiskService.pageBlacklists(queryDTO)
        );
    }

    /**
     * 新增风险名单。
     *
     * POST /admin-api/v1/risk/blacklists
     */
    @PostMapping("/blacklists")
    public Result<RiskOperationVO> createBlacklist(
            @Valid @RequestBody RiskBlacklistCreateDTO createDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_BLACKLIST_ADD
        );

        return Result.success(
                adminRiskService.createBlacklist(createDTO)
        );
    }

    /**
     * 移除风险名单。
     *
     * DELETE /admin-api/v1/risk/blacklists/{blacklistId}
     *
     * 注意：
     * 这里 DELETE 带请求体，用来传 requestId、version、removeReason。
     * Apifox 可以正常测试。
     */
    @DeleteMapping("/blacklists/{blacklistId}")
    public Result<RiskOperationVO> removeBlacklist(
            @PathVariable Long blacklistId,
            @Valid @RequestBody RiskBlacklistRemoveDTO removeDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_BLACKLIST_REMOVE
        );

        return Result.success(
                adminRiskService.removeBlacklist(
                        blacklistId,
                        removeDTO
                )
        );
    }

    // =========================================================
    // 2. 风控案件
    // =========================================================

    /**
     * 分页查询风控案件。
     *
     * GET /admin-api/v1/risk/cases
     */
    @GetMapping("/cases")
    public Result<PageResult<RiskCaseVO>> pageCases(
            @Valid @ModelAttribute RiskCasePageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_CASE_QUERY
        );

        return Result.success(
                adminRiskService.pageCases(queryDTO)
        );
    }

    /**
     * 查询风控案件详情。
     *
     * GET /admin-api/v1/risk/cases/{caseId}
     */
    @GetMapping("/cases/{caseId}")
    public Result<RiskCaseDetailVO> getCaseDetail(
            @PathVariable Long caseId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_CASE_QUERY
        );

        return Result.success(
                adminRiskService.getCaseDetail(caseId)
        );
    }

    /**
     * 分派风控案件。
     *
     * POST /admin-api/v1/risk/cases/{caseId}/assign
     */
    @PostMapping("/cases/{caseId}/assign")
    public Result<RiskOperationVO> assignCase(
            @PathVariable Long caseId,
            @Valid @RequestBody RiskCaseAssignDTO assignDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_CASE_ASSIGN
        );

        return Result.success(
                adminRiskService.assignCase(
                        caseId,
                        assignDTO
                )
        );
    }

    /**
     * 处理风控案件。
     *
     * POST /admin-api/v1/risk/cases/{caseId}/handle
     */
    @PostMapping("/cases/{caseId}/handle")
    public Result<RiskOperationVO> handleCase(
            @PathVariable Long caseId,
            @Valid @RequestBody RiskCaseHandleDTO handleDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_CASE_HANDLE
        );

        return Result.success(
                adminRiskService.handleCase(
                        caseId,
                        handleDTO
                )
        );
    }

    // =========================================================
    // 3. 风险事件
    // =========================================================

    /**
     * 分页查询风险事件。
     *
     * GET /admin-api/v1/risk/events
     */
    @GetMapping("/events")
    public Result<PageResult<RiskEventVO>> pageEvents(
            @Valid @ModelAttribute RiskEventPageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_EVENT_QUERY
        );

        return Result.success(
                adminRiskService.pageEvents(queryDTO)
        );
    }

    /**
     * 查询风险事件详情。
     *
     * GET /admin-api/v1/risk/events/{eventId}
     */
    @GetMapping("/events/{eventId}")
    public Result<RiskEventVO> getEventDetail(
            @PathVariable Long eventId) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_EVENT_QUERY
        );

        return Result.success(
                adminRiskService.getEventDetail(eventId)
        );
    }

    // =========================================================
    // 4. 风控规则
    // =========================================================

    /**
     * 分页查询风控规则。
     *
     * GET /admin-api/v1/risk/rules
     */
    @GetMapping("/rules")
    public Result<PageResult<RiskRuleVO>> pageRules(
            @Valid @ModelAttribute RiskRulePageQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_RULE_QUERY
        );

        return Result.success(
                adminRiskService.pageRules(queryDTO)
        );
    }

    /**
     * 新增风控规则。
     *
     * POST /admin-api/v1/risk/rules
     */
    @PostMapping("/rules")
    public Result<RiskRuleVO> createRule(
            @Valid @RequestBody RiskRuleCreateDTO createDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_RULE_CREATE
        );

        return Result.success(
                adminRiskService.createRule(createDTO)
        );
    }

    /**
     * 修改风控规则。
     *
     * PUT /admin-api/v1/risk/rules/{ruleId}
     */
    @PutMapping("/rules/{ruleId}")
    public Result<RiskRuleVO> updateRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody RiskRuleUpdateDTO updateDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_RULE_UPDATE
        );

        return Result.success(
                adminRiskService.updateRule(
                        ruleId,
                        updateDTO
                )
        );
    }

    /**
     * 删除未启用风控规则。
     *
     * DELETE /admin-api/v1/risk/rules/{ruleId}
     *
     * 注意：
     * 只允许删除未启用规则。
     * 启用中的规则需要先修改为停用，再删除。
     */
    @DeleteMapping("/rules/{ruleId}")
    public Result<RiskOperationVO> deleteRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody RiskRuleDeleteDTO deleteDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_RULE_DELETE
        );

        return Result.success(
                adminRiskService.deleteRule(
                        ruleId,
                        deleteDTO
                )
        );
    }

    // =========================================================
    // 5. 风控统计
    // =========================================================

    /**
     * 查询风控统计。
     *
     * GET /admin-api/v1/risk/statistics
     */
    @GetMapping("/statistics")
    public Result<RiskStatisticsVO> getStatistics(
            @Valid @ModelAttribute RiskStatisticsQueryDTO queryDTO) {

        StpKit.ADMIN.checkPermission(
                PermissionCodeConstant.Admin.RISK_STATISTICS_QUERY
        );

        return Result.success(
                adminRiskService.getStatistics(queryDTO)
        );
    }
}