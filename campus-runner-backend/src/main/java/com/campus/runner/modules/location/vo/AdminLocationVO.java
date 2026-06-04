package com.campus.runner.modules.location.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台地点 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/locations
 */
@Data
public class AdminLocationVO {

    /**
     * 地点 ID。
     */
    private Long locationId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 地点编码。
     */
    private String locationCode;

    /**
     * 地点名称。
     */
    private String locationName;

    /**
     * 地点类型。
     */
    private Integer locationType;

    /**
     * 父级地点 ID。
     */
    private Long parentId;

    /**
     * 详细地址。
     */
    private String addressDetail;

    /**
     * 开放时间，格式 HH:mm:ss。
     */
    private String openTime;

    /**
     * 关闭时间，格式 HH:mm:ss。
     */
    private String closeTime;

    /**
     * 地点状态：0禁用，1启用。
     */
    private Integer locationStatus;

    /**
     * 排序号。
     */
    private Integer sortNo;

    /**
     * 备注。
     */
    private String remark;

    /**
     * 创建时间。
     */
    private LocalDateTime createTime;

    /**
     * 更新时间。
     */
    private LocalDateTime updateTime;
}