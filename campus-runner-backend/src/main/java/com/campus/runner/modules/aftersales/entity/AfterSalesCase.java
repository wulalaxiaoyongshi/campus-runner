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
 * 统一售后案件实体。
 *
 * 对应表：after_sales_case
 *
 * 设计目的：
 * 1. 把投诉、退款、取消申请、评价申诉统一纳入售后工作台。
 * 2. 原业务表仍保存原始事实。
 * 3. after_sales_case 负责统一进度、统一状态、统一后台处理。
 */
@Data
@TableName("after_sales_case")
public class AfterSalesCase implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 售后案件编号。
     */
    private String caseNo;

    /**
     * 案件类型：
     * 1投诉，2订单取消，3退款，4评价申诉，5其他。
     */
    private Integer caseType;

    /**
     * 来源类型：
     * COMPLAINT、ORDER_CANCEL、REFUND、REVIEW_APPEAL、OTHER。
     */
    private String sourceType;

    private Long sourceId;

    private String sourceNo;

    private Long orderId;

    private String orderNo;

    private Long applicantId;

    /**
     * 申请人角色：
     * 1用户，2跑腿员，3管理员，4系统。
     */
    private Integer applicantRole;

    private Long respondentId;

    /**
     * 被处理对象角色：
     * 1用户，2跑腿员，3管理员，4系统。
     */
    private Integer respondentRole;

    private String title;

    private String description;

    /**
     * 案件状态：
     * 0已提交，1待补充证据，2处理中，3待用户确认，
     * 4已解决，5已关闭，6已驳回，7已取消。
     */
    private Integer caseStatus;

    /**
     * 优先级：
     * 1低，2普通，3高，4紧急。
     */
    private Integer priority;

    private Long assigneeAdminId;

    private LocalDateTime slaDeadline;

    private LocalDateTime resolvedTime;

    private LocalDateTime closedTime;

    private String closeReason;

    private String lastEventType;

    private LocalDateTime lastEventTime;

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