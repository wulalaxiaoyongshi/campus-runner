package com.campus.runner.modules.runner.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 跑腿员档案实体。
 *
 * 对应数据库表：runner_profile。
 */
@Data
@TableName("runner_profile")
public class RunnerProfile implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键 ID。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 跑腿员编号。
     */
    private String runnerNo;

    /**
     * 用户 ID。
     */
    private Long userId;

    /**
     * 真实姓名。
     */
    private String realName;

    /**
     * 手机号。
     */
    private String phone;

    /**
     * 学号。
     */
    private String studentNo;

    /**
     * 学院。
     */
    private String college;

    /**
     * 宿舍楼地点 ID。
     */
    private Long dormLocationId;

    /**
     * 宿舍楼名称快照。
     */
    private String dormLocationName;

    /**
     * 跑腿员状态：0禁用，1正常，2冻结，3拉黑。
     */
    private Integer runnerStatus;

    /**
     * 是否允许接单：0否，1是。
     */
    private Integer canAcceptOrder;

    /**
     * 累计接单数。
     */
    private Integer totalOrders;

    /**
     * 累计完成单数。
     */
    private Integer completedOrders;

    /**
     * 取消次数。
     */
    private Integer cancelCount;

    /**
     * 被投诉次数。
     */
    private Integer complaintCount;

    /**
     * 评分。
     */
    private BigDecimal rating;

    /**
     * 认证通过时间。
     */
    private LocalDateTime approvedTime;

    /**
     * 冻结原因。
     */
    private String frozenReason;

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