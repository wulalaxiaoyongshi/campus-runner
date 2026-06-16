package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 用户发起投诉请求。
 */
@Data
public class AppComplaintCreateDTO {

    /**
     * 幂等请求 ID。
     *
     * 原接口文档未写 requestId，
     * 这里按照订单写操作统一幂等要求补充。
     */
    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8至64位之间"
    )
    private String requestId;

    @NotNull(message = "投诉类型不能为空")
    @Min(value = 1, message = "投诉类型不合法")
    @Max(value = 7, message = "投诉类型不合法")
    private Integer complaintType;

    @NotBlank(message = "投诉内容不能为空")
    @Size(
            min = 5,
            max = 1000,
            message = "投诉内容长度必须在5至1000位之间"
    )
    private String complaintContent;

    @Size(
            max = 9,
            message = "投诉证据数量不能超过9个"
    )
    private List<
            @Positive(message = "证据文件ID必须大于0")
                    Long> evidenceFileIds;
}