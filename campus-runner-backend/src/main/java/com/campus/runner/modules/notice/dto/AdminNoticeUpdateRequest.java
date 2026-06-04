package com.campus.runner.modules.notice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台修改公告请求体。
 *
 * 对应接口：
 * PUT /admin-api/v1/notices/{noticeId}
 *
 * 说明：
 * 1. 不直接修改公告状态。
 * 2. 发布和下线分别调用独立接口。
 */
@Data
public class AdminNoticeUpdateRequest {

    /**
     * 公告标题。
     */
    @Size(max = 128, message = "公告标题长度不能超过128位")
    private String noticeTitle;

    /**
     * 公告内容。
     */
    @Size(max = 20000, message = "公告内容长度不能超过20000位")
    private String noticeContent;

    /**
     * 公告类型：1普通公告，2系统通知，3规则说明，4活动公告。
     */
    @Min(value = 1, message = "公告类型只能是1到4")
    @Max(value = 4, message = "公告类型只能是1到4")
    private Integer noticeType;

    /**
     * 是否置顶：0否，1是。
     */
    @Min(value = 0, message = "置顶标识只能是0或1")
    @Max(value = 1, message = "置顶标识只能是0或1")
    private Integer topFlag;
}