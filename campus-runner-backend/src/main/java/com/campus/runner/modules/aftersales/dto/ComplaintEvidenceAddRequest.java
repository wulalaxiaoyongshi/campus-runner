package com.campus.runner.modules.aftersales.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * App 端补充投诉证据请求。
 *
 * POST /app-api/v1/complaints/{complaintId}/evidences
 */
@Data
public class ComplaintEvidenceAddRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(max = 64, message = "requestId长度不能超过64位")
    private String requestId;

    /**
     * 证据文件 ID。
     *
     * 第一版只保存 fileId 关联。
     */
    @Size(max = 9, message = "补充证据不能超过9个")
    private List<Long> evidenceFileIds;

    @Size(max = 500, message = "补充说明长度不能超过500位")
    private String remark;
}