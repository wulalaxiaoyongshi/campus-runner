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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 实时消息实体。
 *
 * 对应表：realtime_message
 */
@Data
@TableName("realtime_message")
public class RealtimeMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private String messageNo;

    private Long conversationId;

    private String conversationNo;

    private Long orderId;

    private String orderNo;

    /**
     * USER / RUNNER / ADMIN / SYSTEM
     */
    private String senderType;

    private Long senderId;

    private String senderNameSnapshot;

    private String senderAvatarSnapshot;

    private String receiverType;

    private Long receiverId;

    /**
     * TEXT / IMAGE / FILE / LOCATION / ORDER_CARD / SYSTEM_NOTICE
     */
    private String messageType;

    private String content;

    private Long fileId;

    private String fileUrl;

    private String fileName;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    private String locationName;

    /**
     * 客户端消息 ID。
     *
     * 用来解决：
     * 1. 小程序重复点击发送。
     * 2. WebSocket 断线重发。
     * 3. 客户端本地消息和服务端消息合并去重。
     */
    private String clientMessageId;

    /**
     * NORMAL / RECALLED / DELETED
     */
    private String messageStatus;

    /**
     * PASS / SENSITIVE / HIDDEN
     */
    private String auditStatus;

    private LocalDateTime recalledTime;

    private String recallReason;

    /**
     * JSON 字段，Java 里先用 String 承接。
     */
    private String extraJson;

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