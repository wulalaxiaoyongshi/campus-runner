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
 * P11 AI 工具白名单实体。
 *
 * 对应表：ai_tool_definition
 */
@Data
@TableName("ai_tool_definition")
public class AiToolDefinition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 工具名称，必须和后端工具实现名称一致。
     */
    private String toolName;

    private String toolDesc;

    /**
     * 工具入参 JSON Schema。
     *
     * MySQL json 字段这里用 String 接收。
     */
    private String inputSchemaJson;

    /**
     * 工具风险等级：1低，2中，3高，4严重。
     */
    private Integer riskLevel;

    /**
     * 是否启用：0否，1是。
     */
    private Integer enabled;

    /**
     * 工具调用超时时间，单位秒。
     */
    private Integer timeoutSeconds;

    /**
     * 每分钟限流次数。
     */
    private Integer rateLimitPerMinute;

    private String remark;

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