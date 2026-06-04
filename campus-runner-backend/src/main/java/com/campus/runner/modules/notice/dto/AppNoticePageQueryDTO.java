package com.campus.runner.modules.notice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 小程序公告分页查询 DTO。
 *
 * 对应接口：
 * GET /app-api/v1/notices
 */
@Data
public class AppNoticePageQueryDTO {

    /**
     * 页码。
     */
    @Min(value = 1, message = "页码必须大于0")
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    @Min(value = 1, message = "每页数量必须大于0")
    @Max(value = 50, message = "每页数量不能超过50")
    private Long pageSize = 10L;

    /**
     * 公告类型：1普通公告，2系统通知，3规则说明，4活动公告。
     */
    @Min(value = 1, message = "公告类型只能是1到4")
    @Max(value = 4, message = "公告类型只能是1到4")
    private Integer noticeType;
}