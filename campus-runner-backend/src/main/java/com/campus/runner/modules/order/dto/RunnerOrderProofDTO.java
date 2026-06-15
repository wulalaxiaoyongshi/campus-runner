package com.campus.runner.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RunnerOrderProofDTO {

    @NotBlank(message = "requestId不能为空")
    @Size(
            min = 8,
            max = 64,
            message = "requestId长度必须在8至64位之间"
    )
    private String requestId;

    /**
     * 已通过文件上传接口上传的文件ID。
     */
    @NotEmpty(message = "至少上传一张凭证")
    @Size(max = 9, message = "凭证数量不能超过9个")
    private List<@Positive(message = "文件ID必须大于0") Long> proofFileIds;

    @Size(max = 255, message = "凭证备注不能超过255位")
    private String proofRemark;
}