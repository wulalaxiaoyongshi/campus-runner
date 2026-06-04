package com.campus.runner.modules.notice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台公告分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/notices
 */
@Data
public class AdminNoticePageQueryDTO {

    /**
     * 页码。
     */
    @Min(value = 1, message = "页码必须大于0")
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    @Min(value = 1, message = "每页数量必须大于0")
    @Max(value = 100, message = "每页数量不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 schoolId。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 超级管理员可传。
     * 普通管理员会被服务端强制限制为自己的 campusId。
     */
    private Long campusId;

    /**
     * 公告标题，模糊查询。
     */
    @Size(max = 128, message = "公告标题长度不能超过128位")
    private String noticeTitle;

    /**
     * 公告类型：1普通公告，2系统通知，3规则说明，4活动公告。
     */
    @Min(value = 1, message = "公告类型只能是1到4")
    @Max(value = 4, message = "公告类型只能是1到4")
    private Integer noticeType;

    /**
     * 公告状态：0草稿，1已发布，2已下线。
     */
    @Min(value = 0, message = "公告状态只能是0到2")
    @Max(value = 2, message = "公告状态只能是0到2")
    private Integer noticeStatus;

    /**
     * 是否置顶：0否，1是。
     */
    @Min(value = 0, message = "置顶标识只能是0或1")
    @Max(value = 1, message = "置顶标识只能是0或1")
    private Integer topFlag;

    /**
     * 创建开始时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 创建结束时间。
     */
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}