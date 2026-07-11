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
 * P12 AI 知识库索引任务实体。
 *
 * 对应表：ai_index_job
 *
 * 说明：
 * 1. 发布和重新索引不会在 HTTP 线程里直接完成。
 * 2. 后台接口只创建 ai_index_job + outbox_event。
 * 3. MQ 消费者异步执行切片、Embedding、写向量库。
 */
@Data
@TableName("ai_index_job")
public class AiIndexJob implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    /**
     * 索引任务编号。
     */
    private String jobNo;

    /**
     * 前端幂等请求ID。
     */
    private String requestId;

    private Long documentId;

    private Long versionId;

    /**
     * 任务类型：
     * PUBLISH / REINDEX。
     */
    private String jobType;

    /**
     * 任务状态：
     * 0待处理，1处理中，2成功，3失败，4已取消。
     */
    private Integer jobStatus;

    private String embeddingModel;

    private String vectorCollection;

    /**
     * 切片策略 JSON。
     */
    private String chunkStrategyJson;

    private Integer totalChunks;

    private Integer successChunks;

    private Integer failedChunks;

    private Integer retryCount;

    private Integer maxRetryCount;

    private LocalDateTime nextRetryTime;

    private LocalDateTime startTime;

    private LocalDateTime finishTime;

    private String errorCode;

    private String errorMessage;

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