package com.campus.runner.modules.organization.vo;

import lombok.Data;

/**
 * 后台学校列表 VO。
 *
 * 对应接口：
 * GET /admin-api/v1/schools
 */
@Data
public class SchoolVO {

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 学校编码。
     */
    private String schoolCode;

    /**
     * 学校名称。
     */
    private String schoolName;

    /**
     * 学校状态：0 禁用，1 启用。
     */
    private Integer schoolStatus;
}