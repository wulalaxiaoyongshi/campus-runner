package com.campus.runner.modules.aftersales.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 售后时间线实体。
 *
 * 对应表：after_sales_timeline
 *
 * 设计原则：
 * 1. 时间线只追加，不覆盖。
 * 2. 用户可见事件和后台内部事件都存在这里。
 * 3. visible_to_user 控制 App 端是否展示。
 */
@Data
@TableName("after_sales_timeline")
public class AfterSalesTimeline implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long caseId;

    private String caseNo;

    private String eventType;

    private String eventTitle;

    private String eventContent;

    private Integer fromStatus;

    private Integer toStatus;

    /**
     * 操作人类型：
     * 1用户，2跑腿员，3管理员，4系统。
     */
    private Integer operatorType;

    private Long operatorId;

    private String operatorNameSnapshot;

    /**
     * 是否用户可见：
     * 0否，1是。
     */
    private Integer visibleToUser;

    /**
     * JSON 快照。
     *
     * 数据库是 json，这里用 String 承接，避免额外 TypeHandler。
     */
    private String snapshotJson;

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