package com.campus.runner.modules.user.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

/**
 * 后台用户分页查询 DTO。
 *
 * 对应接口：
 * GET /admin-api/v1/users
 */
@Data
public class AdminUserPageQueryDTO {

    /**
     * 当前页码。
     */
    @Min(value = 1, message = "页码不能小于1")
    private Long pageNo = 1L;

    /**
     * 每页条数。
     */
    @Min(value = 1, message = "每页条数不能小于1")
    @Max(value = 100, message = "每页条数不能超过100")
    private Long pageSize = 10L;

    /**
     * 学校 ID。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     */
    private Long campusId;

    /**
     * 昵称。
     */
    private String nickname;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 真实姓名。
     */
    private String realName;

    /**
     * 学号。
     */
    private String studentNo;

    /**
     * 用户状态：0禁用，1正常。
     */
    private Integer userStatus;

    /**
     * 跑腿员状态：0未申请，1审核中，2已认证，3拒绝，4冻结。
     */
    private Integer runnerStatus;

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

    /**
     * MySQL LIMIT offset。
     *
     * @return 偏移量
     */
    public Long getOffset() {
        return (pageNo - 1) * pageSize;
    }
}