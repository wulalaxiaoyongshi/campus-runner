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
 * 用户在线状态快照实体。
 *
 * 对应表：realtime_user_presence
 *
 * 注意：
 * Redis 负责实时在线状态。
 * MySQL 只保存最近一次在线状态快照。
 */
@Data
@TableName("realtime_user_presence")
public class RealtimeUserPresence implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * USER / RUNNER / ADMIN
     */
    private String userType;

    private Long userId;

    /**
     * ONLINE / OFFLINE / AWAY / BUSY
     */
    private String presenceStatus;

    private String deviceId;

    /**
     * WECHAT_MINI_PROGRAM / ADMIN_WEB
     */
    private String clientType;

    private LocalDateTime lastSeenTime;

    private LocalDateTime expireTime;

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