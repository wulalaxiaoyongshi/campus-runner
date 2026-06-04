package com.campus.runner.modules.organization.vo;

import lombok.Data;

/**
 * 后台校区列表 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/campuses
 */
@Data
public class CampusVO {

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区编码。
     */
    private String campusCode;

    /**
     * 校区名称。
     */
    private String campusName;

    /**
     * 校区状态：0 禁用，1 启用。
     */
    private Integer campusStatus;
}