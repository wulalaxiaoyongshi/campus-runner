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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * P12 AI 知识库召回测试日志实体。
 *
 * 对应表：ai_retrieval_log
 */
@Data
@TableName("ai_retrieval_log")
public class AiRetrievalLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 召回日志编号。
     */
    private String retrievalNo;

    /**
     * 前端请求ID。
     */
    private String requestId;

    private Long adminId;

    /**
     * 检索场景。
     */
    private String scene;

    /**
     * 脱敏后的查询文本。
     */
    private String queryTextMasked;

    /**
     * 查询文本 SHA-256。
     */
    private String queryHash;

    private Integer topK;

    private BigDecimal minScore;

    /**
     * 过滤条件 JSON。
     */
    private String filtersJson;

    private Integer hitCount;

    /**
     * 召回结果 JSON。
     */
    private String resultJson;

    /**
     * 是否成功：0失败，1成功。
     */
    private Integer success;

    private Long durationMs;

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