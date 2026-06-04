package com.campus.runner.modules.runner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 小程序提交跑腿员申请请求。
 */
@Data
public class AppRunnerApplicationSubmitRequest {

    @NotBlank(message = "真实姓名不能为空")
    @Size(max = 32, message = "真实姓名长度不能超过32位")
    private String realName;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    @Size(max = 64, message = "学号长度不能超过64位")
    private String studentNo;

    @Size(max = 128, message = "学院长度不能超过128位")
    private String college;

    /**
     * 宿舍楼地点 ID。
     */
    private Long dormLocationId;

    /**
     * 学生证照片文件 ID。
     */
    @NotNull(message = "学生证照片不能为空")
    private Long studentCardFileId;
}