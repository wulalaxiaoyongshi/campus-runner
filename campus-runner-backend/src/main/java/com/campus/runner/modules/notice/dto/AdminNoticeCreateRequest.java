package com.campus.runner.modules.notice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台新增公告请求体。
 *
 * 对应接口：
 * POST /admin-api/v1/notices
 *
 * 说明：
 * 1. 新增公告默认是草稿。
 * 2. 发布必须调用 publish 接口。
 */
@Data
public class AdminNoticeCreateRequest {

    /**
     * 学校 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端覆盖为自己的 schoolId。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端覆盖为自己的 campusId。
     */
    private Long campusId;

    /**
     * 公告标题。
     */
    @NotBlank(message = "公告标题不能为空")
    @Size(max = 128, message = "公告标题长度不能超过128位")
    private String noticeTitle;

    /**
     * 公告内容。
     */
    @NotBlank(message = "公告内容不能为空")
    @Size(max = 20000, message = "公告内容长度不能超过20000位")
    private String noticeContent;

    /**
     * 公告类型：1普通公告，2系统通知，3规则说明，4活动公告。
     */
    @NotNull(message = "公告类型不能为空")
    @Min(value = 1, message = "公告类型只能是1到4")
    @Max(value = 4, message = "公告类型只能是1到4")
    private Integer noticeType;

    /**
     * 是否置顶：0否，1是。
     */
    @NotNull(message = "置顶标识不能为空")
    @Min(value = 0, message = "置顶标识只能是0或1")
    @Max(value = 1, message = "置顶标识只能是0或1")
    private Integer topFlag;
}