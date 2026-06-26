package com.campus.runner.modules.aftersales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台添加售后备注请求。
 *
 * POST /admin-api/v1/after-sales-cases/{caseId}/notes
 */
@Data
public class AfterSalesNoteRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 备注类型：
     * 1普通备注，2处理结论，3风险提示。
     */
    @NotNull(message = "备注类型不能为空")
    private Integer noteType;

    /**
     * 可见性：
     * 0仅后台，1用户可见。
     */
    @NotNull(message = "备注可见性不能为空")
    private Integer visibility;

    @NotBlank(message = "备注内容不能为空")
    @Size(max = 1000, message = "备注内容长度不能超过1000位")
    private String content;
}