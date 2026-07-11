package com.campus.runner.modules.risk.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 风控统计 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskStatisticsVO {

    private LocalDateTime beginTime;

    private LocalDateTime endTime;

    /**
     * 风险事件总数。
     */
    private Long eventCount;

    /**
     * 待处理风险事件数。
     */
    private Long pendingEventCount;

    /**
     * 高风险事件数。
     */
    private Long highRiskEventCount;

    /**
     * 风控案件总数。
     */
    private Long caseCount;

    /**
     * 待处理案件数。
     */
    private Long pendingCaseCount;

    /**
     * 生效中风险名单数。
     */
    private Long activeBlacklistCount;

    /**
     * 待处理申诉数。
     */
    private Long pendingAppealCount;

    /**
     * 设备上下文上报数。
     */
    private Long deviceContextCount;

    /**
     * 按风险等级统计。
     */
    private List<StatItem> riskLevelStats;

    /**
     * 按事件类型统计。
     */
    private List<StatItem> eventTypeStats;

    /**
     * 按案件状态统计。
     */
    private List<StatItem> caseStatusStats;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatItem {

        private String key;

        private String name;

        private Long count;
    }
}