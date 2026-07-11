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
 * 跑腿员位置轨迹实体。
 *
 * 对应表：runner_location_track
 */
@Data
@TableName("runner_location_track")
public class RunnerLocationTrack implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long schoolId;

    private Long campusId;

    private Long orderId;

    private String orderNo;

    private Long runnerId;

    /**
     * 位置上报幂等请求 ID。
     */
    private String requestId;

    /**
     * 客户端位置序号。
     */
    private Long clientSeq;

    private BigDecimal longitude;

    private BigDecimal latitude;

    private BigDecimal accuracy;

    private BigDecimal speed;

    private BigDecimal direction;

    private BigDecimal altitude;

    /**
     * 客户端上报时间。
     */
    private LocalDateTime reportTime;

    /**
     * 服务端接收时间。
     */
    private LocalDateTime receiveTime;

    /**
     * 0 正常，1 异常点。
     */
    private Integer abnormalFlag;

    private String abnormalReason;

    /**
     * REST / WEBSOCKET
     */
    private String sourceType;

    /**
     * JSON 字段，Java 里先用 String。
     */
    private String rawJson;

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