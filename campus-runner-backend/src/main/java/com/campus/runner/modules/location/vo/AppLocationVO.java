package com.campus.runner.modules.location.vo;

import lombok.Data;

/**
 * 小程序地点 VO。
 *
 * 对应接口：
 * GET /app-api/v1/locations
 */
@Data
public class AppLocationVO {

    /**
     * 地点 ID。
     */
    private Long locationId;

    /**
     * 地点编码。
     */
    private String locationCode;

    /**
     * 地点名称。
     */
    private String locationName;

    /**
     * 地点类型：1快递站，2宿舍楼，3教学楼，4食堂，5公共区域。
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
     * 排序号。
     */
    private Integer sortNo;
}