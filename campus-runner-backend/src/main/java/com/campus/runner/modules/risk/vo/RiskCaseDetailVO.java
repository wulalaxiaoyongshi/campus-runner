package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 风控案件详情 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskCaseDetailVO {

    private RiskCaseVO riskCase;

    private RiskEventVO sourceEvent;

    private List<RiskCaseLogVO> logs;

    private List<RiskAppealVO> appeals;
}