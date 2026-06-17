package com.campus.runner.modules.message.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 小程序端站内消息分页查询参数。
 */
@Data
public class AppMessagePageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页记录数。
     */
    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 阅读状态：
     * 0 未读
     * 1 已读
     *
     * 为空时查询全部消息。
     */
    private Integer readStatus;
}