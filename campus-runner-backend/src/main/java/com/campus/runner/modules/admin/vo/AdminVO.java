package com.campus.runner.modules.admin.vo;

import lombok.Data;

/**
 * 管理员列表 VO。
 *
 * 对应接口文档中的 AdminVO。
 *
 * 作用：
 * 1. 返回管理员分页列表中的单条管理员数据。
 * 2. 严格按照接口文档返回字段。
 * 3. 不返回 password、email、schoolId、campusId 等敏感字段或文档未声明字段。
 */
@Data
public class AdminVO {

    /**
     * 管理员 ID。
     *
     * 接口文档字段：adminId。
     */
    private Long adminId;

    /**
     * 管理员用户名。
     */
    private String username;

    /**
     * 管理员真实姓名。
     */
    private String realName;

    /**
     * 脱敏后的手机号。
     *
     * 示例：138****5678。
     */
    private String phone;

    /**
     * 管理员状态。
     *
     * 0 表示禁用。
     * 1 表示正常。
     */
    private Integer adminStatus;

    /**
     * 是否超级管理员。
     *
     * 0 表示否。
     * 1 表示是。
     */
    private Integer superAdminFlag;
}