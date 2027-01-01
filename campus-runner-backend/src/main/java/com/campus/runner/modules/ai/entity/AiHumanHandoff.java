package com.campus.runner.modules.ai.entity;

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

@Data
@TableName("ai_human_handoff")
public class AiHumanHandoff implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String conversationNo;
    private Long sessionId;
    private String sessionNo;
    private Long schoolId;
    private Long campusId;
    private Long userId;
    private Long orderId;
    private String orderNo;
    private String status;
    private String priority;
    private String reason;
    private String description;
    private String summary;
    private Long agentAdminId;
    private String agentAdminName;
    private LocalDateTime firstResponseTime;
    private LocalDateTime takeoverTime;
    private LocalDateTime transferTime;
    private LocalDateTime closeTime;
    private String resolutionCode;
    private String resolution;
    private Integer openFlag;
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
