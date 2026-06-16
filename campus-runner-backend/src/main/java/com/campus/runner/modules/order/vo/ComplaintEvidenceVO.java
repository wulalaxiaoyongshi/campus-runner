package com.campus.runner.modules.order.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComplaintEvidenceVO {

    private Long evidenceId;

    private Long fileId;

    private Integer evidenceType;

    private String evidenceTypeText;

    private Long uploaderId;

    private Integer uploaderType;

    private String evidenceRemark;

    /**
     * 根据调用端生成：
     * App：/app-api/v1/files/{fileId}/preview
     * Admin：/admin-api/v1/files/{fileId}/preview
     */
    private String previewUrl;

    private LocalDateTime createTime;
}