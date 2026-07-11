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
 * P11 AI 工具调用日志实体。
 *
 * 对应表：ai_tool_call_log
 *
 * 注意：
 * inputJsonMasked 和 resultJsonMasked 必须保存脱敏后的内容。
 */
@Data
@TableName("ai_tool_call_log")
public class AiToolCallLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 工具调用 ID。
     */
    private String toolCallId;

    /**
     * AI 会话 ID。
     */
    private Long sessionId;

    /**
     * AI 消息 ID，后续 P13 使用。
     */
    private Long messageId;

    /**
     * 小程序用户 ID。
     */
    private Long userId;

    /**
     * 后台管理员 ID。
     */
    private Long adminId;

    /**
     * AI 场景。
     */
    private String scene;

    /**
     * 工具名称。
     */
    private String toolName;

    /**
     * 脱敏后的工具入参 JSON。
     */
    private String inputJsonMasked;

    /**
     * 脱敏后的工具结果 JSON。
     */
    private String resultJsonMasked;

    /**
     * 调用状态：0处理中，1成功，2失败，3超时，4拒绝。
     */
    private Integer callStatus;

    /**
     * 调用耗时，毫秒。
     */
    private Long durationMs;

    private String errorCode;

    private String errorMessage;

    private String traceId;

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