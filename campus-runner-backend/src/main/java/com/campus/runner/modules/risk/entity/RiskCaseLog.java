package com.campus.runner.modules.risk.entity;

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
 * P09 风控案件操作日志实体。
 *
 * 对应表：risk_case_log
 */
@Data
@TableName("risk_case_log")
public class RiskCaseLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long caseId;

    private String caseNo;

    /**
     * 动作类型：CREATE、ASSIGN、HANDLE、CLOSE、APPEAL。
     */
    private String actionType;

    private Integer fromStatus;

    private Integer toStatus;

    /**
     * 操作人类型：1用户，2跑腿员，3管理员，4系统。
     */
    private Integer operatorType;

    private Long operatorId;

    private String actionDesc;

    /**
     * 动作详情 JSON。
     */
    private String actionDetail;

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