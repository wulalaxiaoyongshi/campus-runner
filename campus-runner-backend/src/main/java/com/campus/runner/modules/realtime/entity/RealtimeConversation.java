package com.campus.runner.modules.realtime.entity;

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
 * 实时会话实体。
 *
 * 对应表：realtime_conversation
 *
 * 业务说明：
 * 1. 一个订单对应一个订单会话。
 * 2. 用户和跑腿员通过该会话聊天。
 * 3. 后台管理员可以查询和监管，但第一版不参与聊天。
 */
@Data
@TableName("realtime_conversation")
public class RealtimeConversation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String conversationNo;

    /**
     * ORDER / AI_CUSTOMER_SERVICE / HUMAN_SERVICE
     */
    private String conversationType;

    private Long orderId;

    private String orderNo;

    private String title;

    private Long userId;

    private Long runnerId;

    /**
     * ACTIVE / MUTED / CLOSED / ARCHIVED
     */
    private String conversationStatus;

    private String muteReason;

    private Long mutedBy;

    private LocalDateTime mutedTime;

    private Long lastMessageId;

    private String lastMessageNo;

    private String lastMessageType;

    private String lastMessagePreview;

    private LocalDateTime lastMessageTime;

    private Integer userUnreadCount;

    private Integer runnerUnreadCount;

    /**
     * 乐观锁版本。
     *
     * 当前项目习惯是在 Service 里手动 where version = ?，
     * 所以这里先不加 @Version。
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