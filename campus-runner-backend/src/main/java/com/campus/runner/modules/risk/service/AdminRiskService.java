package com.campus.runner.modules.risk.service;

import com.campus.runner.common.result.PageResult;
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
import com.campus.runner.modules.risk.vo.RiskBlacklistVO;
import com.campus.runner.modules.risk.vo.RiskCaseDetailVO;
import com.campus.runner.modules.risk.vo.RiskCaseVO;
import com.campus.runner.modules.risk.vo.RiskEventVO;
import com.campus.runner.modules.risk.vo.RiskOperationVO;
import com.campus.runner.modules.risk.vo.RiskRuleVO;
import com.campus.runner.modules.risk.vo.RiskStatisticsVO;

/**
 * P09 后台风控 Service。
 */
public interface AdminRiskService {

    /**
     * 分页查询风险名单。
     */
    PageResult<RiskBlacklistVO> pageBlacklists(
            RiskBlacklistPageQueryDTO queryDTO
    );

    /**
     * 新增风险名单。
     */
    RiskOperationVO createBlacklist(
            RiskBlacklistCreateDTO createDTO
    );

    /**
     * 移除风险名单。
     */
    RiskOperationVO removeBlacklist(
            Long blacklistId,
            RiskBlacklistRemoveDTO removeDTO
    );

    /**
     * 分页查询风控案件。
     */
    PageResult<RiskCaseVO> pageCases(
            RiskCasePageQueryDTO queryDTO
    );

    /**
     * 查询风控案件详情。
     */
    RiskCaseDetailVO getCaseDetail(
            Long caseId
    );

    /**
     * 分派风控案件。
     */
    RiskOperationVO assignCase(
            Long caseId,
            RiskCaseAssignDTO assignDTO
    );

    /**
     * 处理风控案件。
     */
    RiskOperationVO handleCase(
            Long caseId,
            RiskCaseHandleDTO handleDTO
    );

    /**
     * 分页查询风险事件。
     */
    PageResult<RiskEventVO> pageEvents(
            RiskEventPageQueryDTO queryDTO
    );

    /**
     * 查询风险事件详情。
     */
    RiskEventVO getEventDetail(
            Long eventId
    );

    /**
     * 分页查询风控规则。
     */
    PageResult<RiskRuleVO> pageRules(
            RiskRulePageQueryDTO queryDTO
    );

    /**
     * 新增风控规则。
     */
    RiskRuleVO createRule(
            RiskRuleCreateDTO createDTO
    );

    /**
     * 修改风控规则。
     */
    RiskRuleVO updateRule(
            Long ruleId,
            RiskRuleUpdateDTO updateDTO
    );

    /**
     * 删除未启用风控规则。
     */
    RiskOperationVO deleteRule(
            Long ruleId,
            RiskRuleDeleteDTO deleteDTO
    );

    /**
     * 查询风控统计。
     */
    RiskStatisticsVO getStatistics(
            RiskStatisticsQueryDTO queryDTO
    );
}