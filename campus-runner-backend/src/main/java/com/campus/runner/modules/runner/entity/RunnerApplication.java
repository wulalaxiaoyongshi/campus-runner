package com.campus.runner.modules.runner.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 跑腿员申请实体。
 *
 * 对应数据库表：runner_application
 */
@Data
@TableName("runner_application")
public class RunnerApplication {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 申请单号。
     */
    private String applicationNo;

    /**
     * 申请用户 ID。
     */
    private Long userId;

    private String realName;

    private String phone;

    private String studentNo;

    private String college;

    private Long dormLocationId;

    private String dormLocationName;

    /**
     * 学生证照片文件 ID。
     */
    private Long studentCardFileId;

    /**
     * 审核状态：0待审核，1审核通过，2审核拒绝，3已撤销。
     */
    private Integer auditStatus;

    /**
     * 审核管理员 ID。
     */
    private Long auditUser;

    private LocalDateTime auditTime;

    private String rejectReason;

    /**
     * 乐观锁版本号。
     */
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;

    @TableLogic
    private Long deleted;
}