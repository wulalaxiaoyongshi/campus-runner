package com.campus.runner.modules.risk.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 小程序提交风控申诉 DTO。
 */
@Data
public class RiskAppealCreateDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 关联风控案件ID。
     * caseId 和 eventId 至少传一个。
     */
    private Long riskCaseId;

    /**
     * 关联风险事件ID。
     */
    private Long riskEventId;

    @NotBlank(message = "申诉类型不能为空")
    @Size(max = 64, message = "申诉类型长度不能超过64位")
    private String appealType;

    @NotBlank(message = "申诉原因不能为空")
    @Size(max = 1000, message = "申诉原因长度不能超过1000位")
    private String appealReason;

    /**
     * 证据文件ID列表。
     */
    private List<Long> evidenceFileIds;
}