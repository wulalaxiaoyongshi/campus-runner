package com.campus.runner.modules.order.entity;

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
 * 投诉证据关联实体。
 *
 * 对应数据库表：complaint_evidence。
 */
@Data
@TableName("complaint_evidence")
public class ComplaintEvidence implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long complaintId;

    private String complaintNo;

    private Long orderId;

    private String orderNo;

    private Long fileId;

    /**
     * 证据类型：
     * 1 图片
     * 2 聊天记录截图
     * 3 其他
     */
    private Integer evidenceType;

    private Long uploaderId;

    /**
     * 上传人类型：
     * 1 用户
     * 2 跑腿员
     * 3 管理员
     */
    private Integer uploaderType;

    private String evidenceRemark;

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