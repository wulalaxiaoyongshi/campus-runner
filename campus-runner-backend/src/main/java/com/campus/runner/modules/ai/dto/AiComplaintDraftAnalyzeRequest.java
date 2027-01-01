package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 小程序投诉草稿 AI 分析请求。
 */
@Data
public class AiComplaintDraftAnalyzeRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8到64位之间"
    )
    private String requestId;

    @NotNull(message = "orderId不能为空")
    @Positive(message = "orderId必须大于0")
    private Long orderId;

    @NotBlank(message = "投诉内容不能为空")
    @Size(
            min = 5,
            max = 4000,
            message = "投诉内容长度必须在5到4000位之间"
    )
    private String complaintText;

    @Size(
            max = 9,
            message = "投诉证据文件最多上传9个"
    )
    private List<
            @NotNull(message = "证据文件ID不能为空")
            @Positive(message = "证据文件ID必须大于0")
                    Long> evidenceFileIds;
}