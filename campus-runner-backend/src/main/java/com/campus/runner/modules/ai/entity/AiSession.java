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

/**
 * P11 AI 会话基础实体。
 *
 * 对应表：ai_session
 *
 * 当前 P11 只建基础表，后续 P13-P16 会复用。
 */
@Data
@TableName("ai_session")
public class AiSession implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String sessionNo;

    private Long userId;

    private Long adminId;

    /**
     * AI 场景。
     */
    private String scene;

    private Long relatedOrderId;

    /**
     * 会话状态：1进行中，2已关闭，3已归档。
     */
    private Integer sessionStatus;

    private String title;

    /**
     * 使用的模型配置编码。
     */
    private String modelProfile;

    /**
     * 人工接管状态：0未接管，1等待人工，2人工处理中，3已关闭。
     */
    private Integer humanStatus;

    private Long lastMessageId;

    private LocalDateTime lastMessageTime;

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

    @TableLogic(value = "0", delval = "UNIX_TIMESTAMP()")
    private Long deleted;
}