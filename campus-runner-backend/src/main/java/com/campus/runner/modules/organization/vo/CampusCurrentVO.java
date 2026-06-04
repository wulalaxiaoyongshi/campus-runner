package com.campus.runner.modules.organization.vo;

import lombok.Data;

/**
 * 小程序当前学校校区响应 VO。
 *
 * 对应接口：
 * GET /app-api/v1/campus/current
 */
@Data
public class CampusCurrentVO {

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 学校名称。
     */
    private String schoolName;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 校区名称。
     */
    private String campusName;
}