package com.campus.runner.modules.user.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 后台修改用户状态 DTO。
 *
 * 对应接口：
 * PATCH /admin-api/v1/users/{userId}/status
 */
@Data
public class AdminUserStatusUpdateDTO {

    /**
     * 用户状态：
     * 0 禁用
     * 1 正常
     */
    @NotNull(message = "用户状态不能为空")
    private Integer userStatus;

    /**
     * 操作备注。
     *
     * 例如：
     * 用户发布违规订单，后台禁用。
     */
    @Size(max = 255, message = "备注长度不能超过255位")
    private String remark;
}