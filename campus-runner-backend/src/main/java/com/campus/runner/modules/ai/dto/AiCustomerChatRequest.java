package com.campus.runner.modules.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class AiCustomerChatRequest {

    @NotBlank(message = "requestId不能为空")
    @Size(min = 8, max = 64, message = "requestId长度必须为8到64")
    private String requestId;

    @NotBlank(message = "消息内容不能为空")
    @Size(min = 1, max = 4000, message = "消息内容长度必须为1到4000")
    private String content;

    @Size(max = 4, message = "最多上传4个文件")
    private List<Long> fileIds;

    private Boolean enableToolCalling = true;

    @Size(max = 64, message = "时区不能超过64个字符")
    private String clientTimezone;
}
