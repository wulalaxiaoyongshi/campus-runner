package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class HumanServiceReplyRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotBlank(message = "clientMessageId不能为空")
    @Size(max = 128, message = "clientMessageId不能超过128个字符")
    private String clientMessageId;

    @NotBlank(message = "回复内容不能为空")
    @Size(max = 2000, message = "回复内容不能超过2000个字符")
    private String content;

    @Size(max = 4, message = "最多上传4个文件")
    private List<Long> fileIds;
}
