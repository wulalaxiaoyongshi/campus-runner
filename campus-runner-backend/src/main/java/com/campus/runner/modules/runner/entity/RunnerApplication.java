package com.campus.runner.modules.runner.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 跑腿员申请实体。
 *
 * 对应数据库表：runner_application。
 */
@Data
@TableName("runner_application")
public class RunnerApplication implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String applicationNo;

    private Long userId;

    private String realName;

    private String phone;

    private String studentNo;

    private String college;

    private Long dormLocationId;

    private String dormLocationName;

    private Long studentCardFileId;

    /**
     * 审核状态：0待审核，1审核通过，2审核拒绝，3已撤销。
     */
    private Integer auditStatus;

    private Long auditUser;

    private LocalDateTime auditTime;

    private String rejectReason;

    /**
     * 乐观锁版本号。
     *
     * 这里不依赖 MyBatis-Plus 乐观锁插件，
     * 审核时用 where version = oldVersion 手动控制并发。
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

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}