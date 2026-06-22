package com.campus.runner.modules.monitor.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 管理端业务告警分页查询请求。
 *
 * 对应接口：
 * GET /admin-api/v1/monitor/alerts
 */
@Data
public class BusinessAlertPageQueryDTO {

    /**
     * 当前页码。
     */
    private Long pageNo = 1L;

    /**
     * 每页数量。
     */
    private Long pageSize = 10L;

    /**
     * 告警状态：0未确认，1已确认，2已解决，3已忽略。
     */
    private Integer alertStatus;

    /**
     * 告警级别：1提示，2一般，3严重，4紧急。
     */
    private Integer alertLevel;

    /**
     * 告警类型。
     */
    private Integer alertType;

    /**
     * 关联业务类型。
     */
    private String bizType;

    /**
     * 关联业务编号。
     */
    private String bizNo;

    /**
     * 关键词。
     *
     * 支持模糊搜索：
     * 1. 告警编号
     * 2. 告警标题
     * 3. 告警内容
     * 4. 业务编号
     */
    private String keyword;

    /**
     * 是否只查询未解决告警。
     */
    private Boolean onlyUnresolved;

    /**
     * 开始时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime beginTime;

    /**
     * 结束时间。
     */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime endTime;
}