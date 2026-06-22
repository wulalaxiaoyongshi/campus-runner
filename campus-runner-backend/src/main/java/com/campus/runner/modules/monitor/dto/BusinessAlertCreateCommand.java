package com.campus.runner.modules.monitor.dto;

import lombok.Data;

/**
 * 内部业务告警创建命令。
 *
 * 注意：
 * 1. 这个类不是 Controller 入参。
 * 2. 不直接暴露给前端。
 * 3. 由订单、提现、AI、风控等内部模块调用。
 *
 * 使用示例：
 *
 * alertKey:
 * ORDER_TIMEOUT:ORDER:10001
 *
 * alertTitle:
 * 订单超时未支付
 *
 * alertContent:
 * 订单创建超过15分钟仍未支付，系统已自动关闭。
 */
@Data
public class BusinessAlertCreateCommand {

    /**
     * 学校 ID。
     *
     * 普通业务告警必须传。
     */
    private Long schoolId;

    /**
     * 校区 ID。
     *
     * 普通业务告警必须传。
     */
    private Long campusId;

    /**
     * 告警去重键。
     *
     * 同一个 alertKey 只保留一条未删除告警。
     *
     * 推荐格式：
     * 告警类型:业务类型:业务ID或业务编号
     *
     * 示例：
     * ORDER_TIMEOUT:ORDER:10001
     * WITHDRAW_TIMEOUT:WITHDRAW:50001
     * AI_TOOL_ERROR:AI_SESSION:80001
     */
    private String alertKey;

    /**
     * 告警标题。
     */
    private String alertTitle;

    /**
     * 告警内容。
     */
    private String alertContent;

    /**
     * 告警类型。
     *
     * 对应 AlertTypeEnum。
     */
    private Integer alertType;

    /**
     * 告警级别。
     *
     * 对应 AlertLevelEnum。
     */
    private Integer alertLevel;

    /**
     * 关联业务类型。
     *
     * 示例：
     * ORDER、WITHDRAW、COMPLAINT、AI、RISK。
     */
    private String bizType;

    /**
     * 关联业务 ID。
     */
    private Long bizId;

    /**
     * 关联业务编号。
     */
    private String bizNo;

    /**
     * 告警来源系统。
     *
     * 不传时默认 campus-runner-backend。
     */
    private String sourceSystem;

    /**
     * 告警来源模块。
     *
     * 示例：
     * order、withdraw、ai、risk。
     */
    private String sourceModule;

    /**
     * 触发规则说明。
     *
     * 示例：
     * 订单创建后15分钟未支付。
     */
    private String triggerRule;

    /**
     * 扩展 JSON。
     *
     * 这里传 JSON 字符串，不引入复杂 TypeHandler。
     */
    private String extraJson;

    /**
     * 操作人 ID。
     *
     * 系统自动任务可传 0。
     */
    private Long operatorId;

    /**
     * 已解决告警再次触发时是否重新打开。
     *
     * 默认 false。
     *
     * 第一版建议：
     * 1. 订单类告警 false，同一个订单只需要一条告警。
     * 2. 系统类告警可以 true，表示异常再次发生要重新打开。
     */
    private Boolean reopenResolved;
}